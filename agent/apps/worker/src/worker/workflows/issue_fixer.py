"""GitHub Issue-Fixer Agent.

Two workflows for the repository configured in ``RepoRef`` (default:
``jin-gonzu/Sodoku-App``):

``propose-issue-fix``
    Reads an issue, asks Mistral for a concrete fix plan and posts it as a
    comment. Nothing is changed in the repository.

``apply-issue-fix``
    Re-reads the issue, verifies that the repository owner has approved the
    plan in a comment, then implements the fix and opens a *draft* pull
    request. Without approval it refuses and explains why.

The approval comment must contain one of ``APPROVAL_WORDS`` (e.g. ``approve``)
and come from the repository owner. All GitHub access goes through the
``github_app`` connector; no secret is stored in code.
"""

from __future__ import annotations

import base64
import json
from datetime import datetime, timezone
from typing import Any

import structlog

import mistralai.workflows as workflows
from mistralai.workflows import Depends
from mistralai.workflows.plugins.mistralai import get_mistral_client
from mistralai.workflows.plugins.mistralai.connectors import (
    ConnectorClient,
    connector,
    uses_connectors,
)
from pydantic import BaseModel, Field

github = connector("github_app")
logger = structlog.get_logger("issue-fixer")

DEFAULT_OWNER = "jin-gonzu"
DEFAULT_REPO = "Sodoku-App"
MODEL = "mistral-large-4"
PLAN_MARKER = "<!-- issue-fixer-agent:plan -->"
APPROVAL_WORDS = ("approve", "approved", "freigabe", "freigegeben", "lgtm")
MAX_FILES_TO_FETCH = 12
MAX_FILE_BYTES = 60_000
TEXT_SUFFIXES = (
    ".py", ".js", ".jsx", ".ts", ".tsx", ".html", ".css", ".json", ".md",
    ".txt", ".yml", ".yaml", ".toml", ".sh", ".cfg", ".ini", ".xml", ".env",
    ".gitignore", ".svg",
)


# --------------------------------------------------------------------------- #
# Input models
# --------------------------------------------------------------------------- #


class RepoRef(BaseModel):
    owner: str = DEFAULT_OWNER
    repo: str = DEFAULT_REPO


class ProposeInput(RepoRef):
    issue_number: int


class ApplyInput(RepoRef):
    issue_number: int


class IssueContext(BaseModel):
    number: int
    title: str
    body: str = ""
    state: str = "open"
    comments: list[dict[str, str]] = Field(default_factory=list)

    def as_prompt(self) -> str:
        thread = "\n\n".join(
            f"Comment by {c.get('author', 'unknown')}:\n{c.get('body', '')}"
            for c in self.comments
        )
        return (
            f"Issue #{self.number}: {self.title}\n\n{self.body}\n\n{thread}".strip()
        )


class FileChange(BaseModel):
    path: str
    content: str


class FixPlan(BaseModel):
    plan: str
    summary: str


class ApprovalResult(BaseModel):
    approved: bool
    approver: str = ""
    plan: str = ""
    reason: str = ""


# --------------------------------------------------------------------------- #
# Helpers (pure)
# --------------------------------------------------------------------------- #


def _payload(result: Any) -> Any:
    """Unwrap a connector tool result into parsed JSON data."""
    if isinstance(result, dict) and isinstance(result.get("content"), list):
        texts = []
        for part in result["content"]:
            if not isinstance(part, dict):
                continue
            if isinstance(part.get("text"), str):
                texts.append(part["text"])
            resource = part.get("resource")
            if isinstance(resource, dict) and isinstance(resource.get("text"), str):
                texts.append(resource["text"])
        raw = "\n".join(texts)
        try:
            return json.loads(raw)
        except (json.JSONDecodeError, TypeError):
            return raw
    return result


def _content_text(content: Any) -> str:
    """Normalise a chat message content (str or content-part list) to text."""
    if isinstance(content, str):
        return content
    if isinstance(content, list):
        pieces = []
        for part in content:
            if isinstance(part, str):
                pieces.append(part)
            elif isinstance(part, dict):
                pieces.append(str(part.get("text") or ""))
            elif hasattr(part, "text"):
                pieces.append(str(getattr(part, "text") or ""))
            else:
                pieces.append(str(part))
        return "".join(pieces)
    return str(content or "")


def _items(payload: Any) -> list:
    """Normalise a connector payload to a list of items."""
    if isinstance(payload, dict):
        for key in ("items", "comments", "results", "issues"):
            if isinstance(payload.get(key), list):
                return payload[key]
        return [payload]
    if isinstance(payload, list):
        return payload
    return []


def _comment_author(comment: dict[str, Any]) -> str:
    user = comment.get("user") or comment.get("author") or {}
    if isinstance(user, dict):
        return str(user.get("login") or user.get("name") or "")
    return str(user)


def _first_issue_dict(data: Any) -> dict[str, Any]:
    """Find the issue dict in an arbitrary connector payload shape."""
    if isinstance(data, list):
        for item in data:
            found = _first_issue_dict(item)
            if found:
                return found
    if isinstance(data, dict):
        if any(k in data for k in ("number", "title", "body", "state")):
            return data
        for key in ("issue", "result", "data"):
            nested = data.get(key)
            found = _first_issue_dict(nested)
            if found:
                return found
    return {}


def _extract_json(text: Any) -> Any:
    """Best-effort JSON extraction from a model reply."""
    text = _content_text(text).strip()
    # strip a markdown code fence if present
    if text.startswith("```"):
        first_newline = text.find("\n")
        if first_newline != -1:
            text = text[first_newline + 1 :]
        if text.rstrip().endswith("```"):
            text = text.rstrip()[:-3]
    text = text.strip()
    try:
        return json.loads(text)
    except json.JSONDecodeError:
        pass
    end = text.rfind("}")
    if end != -1:
        starts = [i for i in range(len(text)) if text[i] == "{" and i < end]
        for start in reversed(starts):
            candidate = text[start : end + 1]
            try:
                return json.loads(candidate)
            except json.JSONDecodeError:
                continue
    raise ValueError("Model reply contains no valid JSON object.")


def _walk_paths(entries: list[dict[str, Any]], depth: int = 0) -> list[str]:
    """Flatten a GitHub directory listing into text-file paths."""
    paths: list[str] = []
    for entry in entries:
        kind = str(entry.get("type") or entry.get("elementType") or "")
        name = str(entry.get("name") or entry.get("path") or "")
        path = str(entry.get("path") or name)
        if not path or path == "..":
            continue
        if kind == "dir" or kind == "folder" or path.endswith("/"):
            continue
        if path.startswith("agent/"):
            continue  # this agent's own deployment code
        if path.lower().endswith(TEXT_SUFFIXES) or "." not in name:
            paths.append(path)
    return sorted(set(paths))


# --------------------------------------------------------------------------- #
# Activities
# --------------------------------------------------------------------------- #


@workflows.activity(name="fetch-issue")
async def fetch_issue(
    owner: str,
    repo: str,
    issue_number: int,
    client: ConnectorClient = Depends(github),
) -> IssueContext:
    """Read the issue and its comment thread from GitHub."""
    raw_issue = _payload(
        await client.call_tool(
            tool_name="issue_read",
            arguments={
                "method": "get",
                "owner": owner,
                "repo": repo,
                "issue_number": issue_number,
            },
        )
    )
    logger.info(
        "issue_read raw payload", payload=repr(raw_issue)[:2000]
    )
    issue = _first_issue_dict(raw_issue)
    raw_comments = _payload(
        await client.call_tool(
            tool_name="issue_read",
            arguments={
                "method": "get_comments",
                "owner": owner,
                "repo": repo,
                "issue_number": issue_number,
            },
        )
    )
    logger.info(
        "issue comments raw payload", payload=repr(raw_comments)[:2000]
    )
    comments_raw = _items(raw_comments)
    comments = [
        {"author": _comment_author(c), "body": str(c.get("body") or "")}
        for c in comments_raw
        if isinstance(c, dict)
    ]
    return IssueContext(
        number=int(issue.get("number") or issue_number),
        title=str(issue.get("title") or ""),
        body=str(issue.get("body") or ""),
        state=str(issue.get("state") or "open").lower(),
        comments=comments,
    )


@workflows.activity(name="draft-fix-plan")
async def draft_fix_plan(
    context: IssueContext,
    repo_slug: str,
    client=Depends(get_mistral_client),
) -> FixPlan:
    """Ask Mistral for a concrete, minimal fix plan for the issue."""
    messages = [
        {
            "role": "system",
            "content": (
                "You are a careful senior developer. You receive a GitHub "
                "issue thread and propose a MINIMAL, concrete fix plan. "
                "Do not refactor unrelated code. Reply with JSON only: "
                '{"summary": "one sentence", "plan": "step-by-step plan '
                'with file names"}'
            ),
        },
        {
            "role": "user",
            "content": f"Repository: {repo_slug}\n\n{context.as_prompt()}",
        },
    ]
    completion = await client.chat.complete_async(
        model=MODEL, messages=messages, response_format={"type": "json_object"}
    )
    raw_content = completion.choices[0].message.content
    logger.info(
        "draft-fix-plan reply received",
        content=repr(_content_text(raw_content))[:2000],
        raw_type=type(raw_content).__name__,
    )
    data = _extract_json(raw_content)
    return FixPlan(plan=str(data["plan"]), summary=str(data.get("summary", "")))


@workflows.activity(name="post-issue-comment")
async def post_issue_comment(
    owner: str,
    repo: str,
    issue_number: int,
    body: str,
    client: ConnectorClient = Depends(github),
) -> str:
    """Post a comment on the issue and return its URL."""
    result = _payload(
        await client.call_tool(
            tool_name="add_issue_comment",
            arguments={
                "owner": owner,
                "repo": repo,
                "issue_number": issue_number,
                "body": body,
            },
        )
    )
    if isinstance(result, dict):
        return str(result.get("html_url") or "")
    return ""


def check_approval(context: IssueContext, owner: str) -> ApprovalResult:
    """Look for the agent's plan comment and an approval by the repo owner.

    Pure function on the issue context fetched before, so no I/O here.
    """
    if context.state != "open":
        return ApprovalResult(
            approved=False, reason=f"Issue #{context.number} is not open."
        )
    plan_comment_index = None
    for index in range(len(context.comments) - 1, -1, -1):
        if PLAN_MARKER in context.comments[index]["body"]:
            plan_comment_index = index
            break
    if plan_comment_index is None:
        return ApprovalResult(
            approved=False,
            reason="No agent plan found. Start 'propose-issue-fix' first.",
        )
    plan_text = context.comments[plan_comment_index]["body"]
    for comment in context.comments[plan_comment_index + 1 :]:
        if comment["author"] != owner:
            continue
        lowered = comment["body"].lower()
        if any(word in lowered for word in APPROVAL_WORDS):
            return ApprovalResult(
                approved=True,
                approver=comment["author"],
                plan=plan_text,
                reason=f"Approved by {comment['author']}.",
            )
    return ApprovalResult(
        approved=False,
        plan=plan_text,
        reason=(
            f"No approval comment by '{owner}' after the plan. "
            f"Reply with 'approve' to the plan comment to allow the fix."
        ),
    )


@workflows.activity(name="list-repo-files")
async def list_repo_files(
    owner: str,
    repo: str,
    client: ConnectorClient = Depends(github),
) -> list[str]:
    """List text files at the repository root (max 2 levels)."""
    paths: list[str] = []
    for path in ("", "/"):
        try:
            entries = _items(
                _payload(
                    await client.call_tool(
                        tool_name="get_file_contents",
                        arguments={"owner": owner, "repo": repo, "path": path},
                    )
                )
            )
        except Exception:  # noqa: BLE001 - try both root notations
            continue
        paths = _walk_paths([e for e in entries if isinstance(e, dict)])
        if paths:
            break
    # Include one more level of directories commonly holding sources.
    if paths:
        return paths
    raise RuntimeError(f"Could not list files of {owner}/{repo}.")


@workflows.activity(name="select-files")
async def select_files(
    context: IssueContext,
    plan: str,
    paths: list[str],
    client=Depends(get_mistral_client),
) -> list[str]:
    """Let the model pick the files needed for the fix."""
    listing = "\n".join(paths)
    messages = [
        {
            "role": "system",
            "content": (
                "You receive a GitHub issue, a fix plan and the list of files "
                "in the repository root. Select ONLY the files that must be "
                "read or changed to implement the plan. Reply with JSON only: "
                '{"files": ["path", ...]} (maximum 12 files).'
            ),
        },
        {
            "role": "user",
            "content": (
                f"Issue:\n{context.as_prompt()}\n\nPlan:\n{plan}\n\n"
                f"Files:\n{listing}"
            ),
        },
    ]
    completion = await client.chat.complete_async(
        model=MODEL, messages=messages, response_format={"type": "json_object"}
    )
    data = _extract_json(_content_text(completion.choices[0].message.content))
    selected = [str(p) for p in data.get("files", []) if p]
    return selected[:MAX_FILES_TO_FETCH]


@workflows.activity(name="fetch-file-contents")
async def fetch_file_contents(
    owner: str,
    repo: str,
    paths: list[str],
    client: ConnectorClient = Depends(github),
) -> dict[str, str]:
    """Fetch the contents of the selected files from GitHub."""
    contents: dict[str, str] = {}
    for path in paths[:MAX_FILES_TO_FETCH]:
        payload = _payload(
            await client.call_tool(
                tool_name="get_file_contents",
                arguments={"owner": owner, "repo": repo, "path": path},
            )
        )
        logger.info(
            "get_file_contents raw payload",
            path=path,
            payload=repr(payload)[:3000],
        )
        if isinstance(payload, str):
            # "successfully downloaded text file (SHA: ...)" on the first
            # line, then the file content in a resource part.
            _, _, file_content = payload.partition("\n")
            if file_content:
                if len(file_content.encode("utf-8")) <= MAX_FILE_BYTES:
                    contents[path] = file_content
            continue
        items = [payload] if isinstance(payload, dict) else _items(payload)
        for item in items:
            if not isinstance(item, dict):
                continue
            if item.get("type") not in (None, "file"):
                continue
            raw = item.get("content")
            if raw is None:
                continue
            if item.get("encoding") == "base64":
                try:
                    raw = base64.b64decode(raw).decode("utf-8", errors="replace")
                except Exception:  # noqa: BLE001 - skip undecodable file
                    continue
            raw = str(raw)
            if len(raw.encode("utf-8")) <= MAX_FILE_BYTES:
                contents[str(item.get("path") or path)] = raw
    return contents


@workflows.activity(name="write-fixed-files")
async def write_fixed_files(
    context: IssueContext,
    plan: str,
    files: dict[str, str],
    client=Depends(get_mistral_client),
) -> tuple[list[FileChange], str]:
    """Let the model write the full new content of each changed file."""
    files_block = "\n\n".join(
        f"--- FILE: {path} ---\n{content}" for path, content in files.items()
    )
    messages = [
        {
            "role": "system",
            "content": (
                "You are a senior developer implementing an approved fix. "
                "Return the COMPLETE new content for every file you change. "
                "Do not invent files you were not shown. Reply with JSON "
                'only: {"changes": [{"path": "...", "content": "full new '
                'file content"}], "pr_title": "short title"}'
            ),
        },
        {
            "role": "user",
            "content": (
                f"Issue:\n{context.as_prompt()}\n\nApproved plan:\n{plan}\n\n"
                f"Current files:\n{files_block}"
            ),
        },
    ]
    completion = await client.chat.complete_async(
        model=MODEL,
        messages=messages,
        max_tokens=20000,
        response_format={"type": "json_object"},
    )
    raw_content = completion.choices[0].message.content
    logger.info(
        "write-fixed-files reply received",
        finish_reason=str(completion.choices[0].finish_reason),
        content=repr(_content_text(raw_content))[:3000],
    )
    data = _extract_json(raw_content)
    logger.info("write-fixed-files parsed data", keys=sorted(data.keys()) if isinstance(data, dict) else type(data).__name__)
    raw_changes: list = []
    if isinstance(data, dict):
        for key in ("changes", "files", "changed_files"):
            value = data.get(key)
            if isinstance(value, list):
                raw_changes = value
                break
    changes = [
        FileChange(path=str(c["path"]), content=str(c["content"]))
        for c in raw_changes
        if isinstance(c, dict) and c.get("path") and c.get("content")
    ]
    if not changes:
        raise RuntimeError("The model produced no file changes.")
    title = str(data.get("pr_title") or f"Fix issue #{context.number}")
    return changes, title


@workflows.activity(name="open-draft-pr")
async def open_draft_pr(
    owner: str,
    repo: str,
    issue_number: int,
    changes: list[FileChange],
    pr_title: str,
    plan: str,
    client: ConnectorClient = Depends(github),
) -> str:
    """Create a branch, push the fixed files and open a draft PR."""
    stamp = datetime.now(timezone.utc).strftime("%Y%m%d%H%M%S")
    branch = f"issue-fixer/{issue_number}-{stamp}"
    await client.call_tool(
        tool_name="create_branch",
        arguments={"owner": owner, "repo": repo, "branch": branch},
    )
    await client.call_tool(
        tool_name="push_files",
        arguments={
            "owner": owner,
            "repo": repo,
            "branch": branch,
            "message": f"Fix issue #{issue_number} (agent-generated)",
            "files": [
                {"path": c.path, "content": c.content} for c in changes
            ],
        },
    )
    pr = _payload(
        await client.call_tool(
            tool_name="create_pull_request",
            arguments={
                "owner": owner,
                "repo": repo,
                "title": pr_title,
                "head": branch,
                "base": "master",
                "draft": True,
                "body": (
                    f"Automated fix for issue #{issue_number}.\n\n"
                    f"Approved plan:\n{plan}\n\nCloses #{issue_number}"
                ),
            },
        )
    )
    if isinstance(pr, dict):
        return str(pr.get("html_url") or "")
    return ""


# --------------------------------------------------------------------------- #
# Workflows
# --------------------------------------------------------------------------- #


@workflows.workflow.define(
    name="propose-issue-fix",
    on_behalf_of=True,
)
@uses_connectors(github)
class ProposeIssueFixWorkflow:
    @workflows.workflow.entrypoint
    async def run(self, input: ProposeInput) -> str:
        context = await fetch_issue(input.owner, input.repo, input.issue_number)
        if context.state != "open":
            return f"Issue #{input.issue_number} is not open, nothing proposed."
        plan = await draft_fix_plan(
            context, f"{input.owner}/{input.repo}"
        )
        body = (
            f"{PLAN_MARKER}\n## 🤖 Fix-Vorschlag des Issue-Fixer-Agents\n\n"
            f"**Kurzfassung:** {plan.summary}\n\n**Plan:**\n{plan.plan}\n\n"
            "---\nWenn du einverstanden bist, antworte mit **approve**. "
            "Danach den Workflow `apply-issue-fix` starten, um den Fix als "
            "Draft-Pull-Request umzusetzen."
        )
        url = await post_issue_comment(
            input.owner, input.repo, input.issue_number, body
        )
        return f"Vorschlag gepostet: {url}"


@workflows.workflow.define(
    name="apply-issue-fix",
    on_behalf_of=True,
)
@uses_connectors(github)
class ApplyIssueFixWorkflow:
    @workflows.workflow.entrypoint
    async def run(self, input: ApplyInput) -> str:
        context = await fetch_issue(input.owner, input.repo, input.issue_number)
        approval = check_approval(context, input.owner)
        if not approval.approved:
            return f"Abgelehnt: {approval.reason}"
        paths = await list_repo_files(input.owner, input.repo)
        selected = await select_files(context, approval.plan, paths)
        if not selected:
            return "Keine passenden Dateien gefunden, kein Fix erstellt."
        files = await fetch_file_contents(input.owner, input.repo, selected)
        changes, pr_title = await write_fixed_files(
            context, approval.plan, files
        )
        pr_url = await open_draft_pr(
            input.owner,
            input.repo,
            input.issue_number,
            changes,
            pr_title,
            approval.plan,
        )
        note = await post_issue_comment(
            input.owner,
            input.repo,
            input.issue_number,
            f"✅ Draft-Pull-Request erstellt: {pr_url}",
        )
        return f"Draft-PR geöffnet: {pr_url} (Kommentar: {note})"
