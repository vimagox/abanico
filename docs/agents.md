# With AI agents

Abanico is built so that an AI agent can build a component the way a person would: read the catalog, write a component and its variants,
look at them, run the checks, and hand the pictures to a person to approve. The agent reaches Abanico through an MCP (Model Context
Protocol) server for your project.

It builds an app's screens the same way, each state a variant on sample data: see [An app's screens](workflows.md#an-apps-screens).
The open workbench follows the agent's builds, so a person sees each change as it is compiled. It is for looking: the checks decide.

## Set it up

```sh
./gradlew abanicoMcp
```

writes `build/abanico/mcp/abanico-mcp` (and `abanico-mcp.bat`) and prints what to add to the agent's MCP settings, such as `.mcp.json`
for Claude Code:

```json
{
  "mcpServers": {
    "abanico": { "command": "/path/to/acme-workbench/build/abanico/mcp/abanico-mcp" }
  }
}
```

Write it again after your build's dependencies change. Before each tool that reads your project, the server compiles it
and the modules it depends on
(`./gradlew -q --offline abanicoClasses`) and reads their classes again when they changed, so the agent sees its last edit without a restart. A
compile error is the tool's answer.

## The tools

| Tool | What it does |
|---|---|
| `guide` | how to build a component with Abanico: the agent reads it first |
| `list_variants` | the components and their variants' ids |
| `manifest` | the catalog as JSON: each variant's description, source, inputs (kind, starting value, choices, range) and outputs |
| `render_variant` | a variant as a picture, with input values of the agent's own: the agent sees it |
| `check_variants` | the checks, as JSON, with a picture of each variant that changed or failed (the difference in pink) |
| `new_component` | a new component's files; in a [library's own repository](workflows.md#a-library-repository), each in its module |
| `promote_component` | moves a done component to its library; refuses, and says why, until it is done |
| `acceptance` | which components a person [accepted](accepting.md), which changed since (and which of their variants), which are not yet; it only reads |
| `export_site` | the catalog as a static web site |

**There is no tool to approve a picture or to accept a component**, and promote cannot be forced through the server. Approval and
acceptance are a person's: the agent says which pictures wait, and why it thinks they are right, and which components are not yet
[accepted](accepting.md) (it may write a list of those to accept, never a line of `accepted.txt`). See [Workflows](workflows.md) for how a person and an agent work together.

## Without MCP

An agent that runs commands can use the Gradle tasks directly: `abanicoManifest`, `abanicoRender` (and then read the PNG),
`abanicoCheck`, `abanicoNew`, `abanicoPromote`. The repository's `AGENTS.md` and [the guide](guide.md) are written for agents too.
