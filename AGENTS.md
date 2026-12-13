# Repository working agreements

## Versioning

- Consider version impact on every change without waiting for a reminder. EasyKnack
  and GLSwing are independently versioned; do not keep their numbers in lockstep.
- Keep the product version in Maven as the single source of truth. Derive display
  versions and diagnostic metadata from generated build information, not literals.
- Assess the cumulative changes since the last release: compatible fixes require
  a patch release, compatible features a minor release, and incompatible public
  contracts a major release once stable. During 0.x development use minor releases
  for breaking changes and explicitly document them; do not declare 1.0 automatically.
- Maintain the next development version autonomously when the scope warrants it.
  Once that version already covers a change, do not increment it again for every
  edit, commit or compilation. If no release baseline exists, retain the current
  development version and record the intended first release rather than guessing.
- Documentation-only changes and tests alone do not require a product-version bump.
- Record user-visible changes and compatibility implications in concise English
  release notes, separate from user documentation and implementation history.
- Package builds should generate build identity automatically: CI run number and
  retry identity for official builds; an explicitly local identity for local builds;
  Git commit and dirty-worktree status for both. Never invent CI numbers or imply
  that a local counter is globally unique. Eclipse incremental compilation must not
  increment the product version or modify tracked version files.
- Preferred display: `0.2.0 — Build 147 (d48b02c)`; SemVer build metadata uses `+`,
  while `-` denotes prerelease identifiers. Retain Maven SNAPSHOT conventions for
  development artifacts. Keep installer version constraints separate from display.
- Keep document-format, plugin ABI and audio-host protocol versions separate from
  the product version; change them only when the corresponding contract changes.
- Never overwrite an existing released artifact with different contents. Release
  tags such as `v0.2.0`, publishing and pushing remain actions requiring user scope;
  ordinary version maintenance does not itself authorize a release.
- Package identity generation and the Help/About display are implemented; see
  docs/development/BUILD-IDENTITY.md. Windows installers use the numeric Maven product version.
  Official release CI remains pending. Manual GitHub publication uses the reviewed
  packaging/source/checksum workflow; do not claim CI builds or signing are ready.

## Code navigation

- Start with [docs/development/CODE-MAP.md](docs/development/CODE-MAP.md) and read only the relevant section.
- Use the map to locate owning files and nearby tests, then verify current code;
  the map is not an API contract. Avoid repeated repository-wide exploration.
- Update affected map entries when moving files, adding a subsystem or changing
  ownership. Keep entries concise and task-oriented, without debugging history.
- Batch related edits and focused checks. Run required broader builds once after
  the change is assembled; repeat only for new changes, failures or unresolved risks.

## Documentation

- User documentation is task-oriented and independent of Eclipse. Node references
  are maintained manually in German and English; follow
  [docs/development/NODE-DOCUMENTATION.md](docs/development/NODE-DOCUMENTATION.md).
- When a documented node's ports, controls, ranges, defaults, units, rates,
  visibility, routing or behavior change, update both language references in the
  same commit. Automate rendering and validation, not selected technical content.
- Keep developer setup, historical decisions and debugging accounts separate from
  user instructions. Node details belong in a linked reference, not the quick start.
- Preserve manual edits and keep GLSwing an external Maven dependency.

## Formula language changes

- Treat a syntax change as a compiler and editor change. Update parsing,
  diagnostics, syntax highlighting, completion and contextual help wherever
  the new syntax affects them. Derive highlighting roles from syntax or
  resolved symbols. Reuse theme roles and add a role when a new language
  construct needs a visual distinction.
- Define spacing and indentation for new syntax in the formatter. Keep one
  space around binary operators and after commas, keep unary operators next
  to their operands, and write control headers as `if (condition)` and
  calls as `input.method(arg)`. Preserve strings, comments and program
  semantics. Test that formatting twice gives the same result.
- Verify compiler and editor behavior together. Check interpreter and
  generated native behavior for execution changes. Document syntax and
  compatibility in both Formula language guides and in the release notes.
- For arrays and spectral resources, define dimensions, index order,
  bounds, ownership and lifetime before adding syntax. Keep allocations
  off the audio thread. See the [spectral access proposal](docs/development/FORMULA-SPECTRAL-ACCESS.md).

## Commits

- Commit completed, coherent changes regularly and autonomously after relevant
  checks pass. Prefer one focused commit per logical feature or fix; do not wait
  for a reminder or accumulate unrelated completed work into a large commit.
- Review the diff and stage explicit files or hunks. Preserve user edits and
  existing staged work; do not sweep unrelated changes into a commit. Split mixed
  changes where safe, and leave uncertain pre-existing work untouched.
- Use concise English commit messages describing the change and its purpose.
  Keep EasyKnack and GLSwing commits separate, with required library changes
  committed before their consumer changes when practical.
- Do not commit generated binaries, caches, local settings or secrets. Record
  relevant validation and disclose any checks that could not be completed.
- Local commits are authorized by this agreement. Pushing, creating release tags
  and publishing artifacts still require explicit user scope.
