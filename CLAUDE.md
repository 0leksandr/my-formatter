# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Two independent tools that visually align Go and PHP parameters, like gofmt aligns struct fields, without changing the text. Go aligns the type column (name first); PHP aligns the `$name` column (type and modifiers first). In both, the operators of consecutive single-line assignments (`=`, `:=`, `+=`, `.=`, ...) are right-aligned.

- **JetBrains plugin** (Kotlin, `src/`): adds invisible inline inlays (space-width) in the editor and in diff viewers. One plugin for GoLand and PhpStorm.
- **Userscript** (`js/gitlab/`): the same idea for GitLab merge request diffs (`gitlab.*`), in plain JS with no build step.

## Commands

Source `env.sh` first. It points `JAVA_HOME` at GoLand's bundled JBR, and puts the Gradle home (`.gradle-home`) and temp dir (`.tmp`) inside the repo.

```
source env.sh
./gradlew test                                                  # Go tests, in a GoLand sandbox
./gradlew testPhpStorm                                          # PHP tests, in a PhpStorm sandbox
./gradlew test --tests '*GofmtStructParityTest'                 # one class
./gradlew test --tests '*GoFormatterPlatformTest.<methodName>'  # one test
./gradlew buildPlugin                                           # plugin zip in build/distributions
./gradlew runIde                                                # sandbox GoLand

node js/gitlab/*.test.cjs                                       # GitLab userscript tests
```

Targets 2026.2.4 (`sinceBuild = 262`) and JVM toolchain 25. Compiles against GoLand plus the PHP plugin from the marketplace; `testPhpStorm` downloads PhpStorm. The Gradle IntelliJ Platform plugin downloads the IDEs into `.intellijPlatform`.

Go and PHP plugins cannot load in one sandbox (the PHP plugin needs `php-capable`, which GoLand lacks), and IntelliJ Ultimate fails its own test harness on a closed-source startup extension. That is why tests are split into two sandboxes: `test` excludes `PhpFormatterPlatformTest`, `testPhpStorm` runs only it.

## Plugin architecture (`src/main/kotlin`)

`plugin.xml` depends only on the platform. Go and PHP are optional dependencies loaded from `go.xml` / `php.xml`, each registering a `LanguageSupport` (`LanguageSupport.kt`, extension point `languageSupport`). Only the per-language files touch language PSI: `GoSupport.kt`, `PhpSupport.kt` and the collectors below. `MissingLanguageActivity` warns once per IDE session when no `LanguageSupport` is registered, i.e. the IDE has neither Go nor PHP.

The pipeline is a pure core wrapped by IDE glue:

1. `LanguageSupport.collect` reads the PSI and turns declarations into plain `Decl`s. Parameters and assignments are two independent features, each with its own collector per language, and `collect` runs only the ones switched on in `FormatterSettings` (`Settings.kt`: persistent application service plus the Tools settings page, which refreshes open editors on apply). Go: `GoParameters.kt` (`GoParamCollector`: `GoFunctionOrMethodDeclaration`, `GoMethodSpec`) and `GoAssignments.kt` (`GoAssignmentCollector`: `GoAssignmentStatement`, `GoShortVarDeclaration`). PHP: `PhpParameters.kt` (`Function`, `Parameter`) and `PhpAssignments.kt` (`Statement` holding an `AssignmentExpression`). In `Decl`, `alignOffset`/`alignColumn` describe the aligned cell: the type for Go parameters, the `$name` for PHP. For an assignment `alignOffset` is where the operator starts (where padding goes) and `alignColumn` is where it ends, so operators of different width right-align (`AssignmentDecl.kt`). Assignments are grouped per parent block.
2. `Grouping.kt` (`groupDecls`) splits `Decl`s into alignment groups. It mimics gofmt and `text/tabwriter`: a run of declarations on consecutive lines forms a group, and blank or comment lines, unnamed params, multi-declaration lines and names split across lines end the run.
3. `Calculation.kt` (`calculateInlays`) pads every member to the widest type column in its group, giving `InlayPlan(offset, extraCells)`.
4. `Rendering.kt` (`InlayApplier`, `SpaceRenderer`) diffs the plan against the existing inlays and only adds or disposes what changed. `plainSpaceWidth` uses the fractional width on purpose, because the int variant drifts.
5. `Lifecycle.kt` (`EditorFormatter`) attaches per editor through `FormatterEditorFactoryListener`. It debounces document changes (150ms), waits for the PSI commit, computes in a non-blocking read action, applies on the UI thread, and reschedules if the document changed meanwhile. Diff editors have no PSI of their own, so the language is detected from the virtual file type (`LanguageSupport.forFileType`) and the text is parsed as a throwaway file (`createDetached`).

Steps 2 and 3 take only plain data (`Decl`, `Member`), so they are testable without the IDE.

## Tests

- `GofmtStructParityTest`: plain JUnit. It renders the computed inlays as spaces and compares against real `gofmt` output for struct-like bodies. It uses `ParseSupport.kt`, a minimal one-declaration-per-line parser that stands in for the PSI.
- `GoFormatterPlatformTest`: `BasePlatformTestCase` with the real Go PSI and editor, including diff editors and undo.
- `PhpFormatterPlatformTest`: the same for PHP, run only by `testPhpStorm`.
- The GitLab userscript test (`js/gitlab/*.test.cjs`) applies the computed gaps to text and compares the result.

## Userscript

`pads(lines, lang, features)` is the pure function, exported for the test; it composes `paramPads` and `assignPads`, each switched by `FEATURES`. The DOM glue below it runs only when `document` exists. It matches signatures with regexes per language (`KINDS`: Go `func ... {` and `interface { ... }`, PHP `function ... {`), so it has no PSI. Assignments are matched per line (`ASSIGN`) and only when `lang`, taken by `detectLang` from the extension of the file path in the file's header (`[data-testid="rd-diff-file-header"]`), is Go or PHP, because the script runs on every file of a merge request. Keep its grouping rules in step with the plugin's.

## Rules

- **Stay inside the project directory.** Never write anything outside the project directory, except `/tmp` (the session scratchpad under `/private/tmp` counts) and Claude's memory files. That includes installing anything system-wide or user-wide, and editing dotfiles. If something outside is needed, ask the user and they will do it. Why: the project must be self-sustainable and contain everything it needs; the user handles anything environment-level themselves.
- **Keep builds contained.** Always `source env.sh` before `./gradlew`: it pins `GRADLE_USER_HOME`, `TMPDIR` and `java.io.tmpdir` to the project, and `gradle.properties` uses the in-process Kotlin compiler so no Kotlin daemon writes to `~/Library` or `$TMPDIR`. Without `env.sh`, Gradle writes to `~/.gradle`. The only external reference is the read-only JDK 25 in GoLand's JBR. Before running anything else that could write elsewhere (`brew install`, `npm -g`, IDE caches in `~`), stop and ask.

## Diff viewers

Side-by-side diff viewers are supported (see `Lifecycle.kt` above). The unified viewer is deliberately not: its document interleaves both versions, so it isn't valid Go or PHP and PSI collection would be wrong. Don't attempt it.
