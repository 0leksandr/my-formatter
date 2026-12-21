# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Two independent tools that visually align Go and PHP parameters, like gofmt aligns struct fields, without changing the text. Go aligns the type column (name first); PHP aligns the `$name` column (type and modifiers first). In both, the operators of consecutive single-line assignments (`=`, `:=`, `+=`, `.=`, ...) are right-aligned. The plugin also right-aligns the `=`/`+=` of shell assignments; shell has no parameters to align.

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

`plugin.xml` depends only on the platform. Go, PHP and Shell Script (`com.jetbrains.sh`, bundled in most JetBrains IDEs) are optional dependencies loaded from `go.xml` / `php.xml` / `sh.xml`, each registering a `LanguageSupport` (`LanguageSupport.kt`, extension point `languageSupport`). Only the per-language files touch language PSI: `GoSupport.kt`, `PhpSupport.kt`, `ShSupport.kt` and the collectors below. Once per IDE session, `SupportedLanguagesActivity` shows a bubble listing the languages it works on in this IDE (`LanguageSupport.displayName`: Go, PHP, Shell), or a warning when there is none.

The pipeline is a pure core wrapped by IDE glue:

1. `LanguageSupport.collect` reads the PSI and turns declarations into plain `Decl`s. Parameters and assignments are two independent features, each with its own collector per language, and `collect` runs only the ones switched on in `FormatterSettings` (`Settings.kt`: persistent application service plus the Tools settings page, which refreshes open editors on apply). Go: `GoParameters.kt` (`GoParamCollector`: `GoFunctionOrMethodDeclaration`, `GoMethodSpec`) and `GoAssignments.kt` (`GoAssignmentCollector`: `GoAssignmentStatement`, `GoShortVarDeclaration`). PHP: `PhpParameters.kt` (`Function`, `Parameter`) and `PhpAssignments.kt` (`Statement` holding an `AssignmentExpression`), plus `PhpProperties.kt` (`PhpClassFieldsList`, constants left out), whose `$name` column belongs to the parameters feature and whose default's `=` belongs to the assignments feature, and `PhpArguments.kt` (named arguments, value column, parameters feature; they have no PSI element, so a `ParameterList`'s children are split at commas into identifier, colon, value). Shell: only `ShAssignments.kt` (`ShAssignmentCommand`, alone or as the only assignment and last argument of `local`/`export`/`readonly`/`declare`/`typeset`; `A=1 cmd` is a command's environment, not a statement). Each top-level shell statement sits in its own `ShCommandsList`, so the collector steps out of it to group siblings. In `Decl`, `alignOffset`/`alignColumn` describe the aligned cell: the type for Go parameters, the `$name` for PHP. For an assignment `alignOffset` is where the operator starts (where padding goes) and `alignColumn` is where it ends, so operators of different width right-align (`AssignmentDecl.kt`). Assignments are grouped per parent block. `Decl.commentGap` is the run of spaces before the aligned line's trailing comment (`Comments.kt`, `trailingCommentGap`).
2. `Grouping.kt` (`groupDecls`) splits `Decl`s into alignment groups. It mimics gofmt and `text/tabwriter`: a run of declarations on consecutive lines forms a group, and blank or comment lines, unnamed params, multi-declaration lines and names split across lines end the run.
3. `Calculation.kt` (`calculateInlays`) pads every member to the widest type column in its group, giving `InlayPlan(offset, extraCells, hidden)`. A line can hold cells of two groups (a PHP property's `$name` and `=`), so a member is measured after the padding of earlier cells on its `Member.line`, recomputed until it settles. When a line padded by N in all has a trailing comment with at least N+1 spaces in front, `hidden` is N of those spaces, so the comment keeps its column.
4. `Rendering.kt` (`InlayApplier`, `SpaceRenderer`) diffs the plan against the existing inlays and only adds or disposes what changed. Hidden spaces become collapsed fold regions that never expand, with an empty placeholder, marked with a user-data key so only the plugin's own regions are touched (`hiddenRegions`); `clear` removes both. `plainSpaceWidth` uses the fractional width on purpose, because the int variant drifts.
5. `Lifecycle.kt` (`EditorFormatter`) attaches per editor through `FormatterEditorFactoryListener`. It debounces document changes (150ms), waits for the PSI commit, computes in a non-blocking read action, applies on the UI thread, and reschedules if the document changed meanwhile. Diff editors have no PSI of their own, so the language is detected from the virtual file type (`LanguageSupport.forFileType`) and the text is parsed as a throwaway file (`createDetached`).

Steps 2 and 3 take only plain data (`Decl`, `Member`), so they are testable without the IDE.

The plugin is dynamic (installs, updates and unloads without an IDE restart), and this has to stay true. `AttachOpenEditorsActivity` attaches to editors that were already open when the plugin loaded, and `UnloadListener` detaches every `EditorFormatter` and disposes its inlays before unload. Anything new that holds editor state or registers listeners must be undone in that path.

## Tests

- `GofmtStructParityTest`: plain JUnit. It renders the computed inlays as spaces and compares against real `gofmt` output for struct-like bodies. It uses `ParseSupport.kt`, a minimal one-declaration-per-line parser that stands in for the PSI.
- `GoFormatterPlatformTest`: `BasePlatformTestCase` with the real Go PSI and editor, including diff editors and undo.
- `GoFeatureSettingsPlatformTest`: each feature in `FormatterSettings` can be switched off without affecting the other. It resets the settings in `tearDown`, because they are an application service shared across tests.
- `PhpFormatterPlatformTest`: the same for PHP, run only by `testPhpStorm`.
- `ShFormatterPlatformTest`: shell assignments, run by `test` (GoLand bundles the Shell Script plugin).
- The GitLab userscript test (`js/gitlab/*.test.cjs`) applies the computed gaps to text and compares the result.

## Userscript

`pads(lines, lang, features)` is the pure function, exported for the test; it composes `paramPads` and `assignPads`, each switched by `FEATURES`, `propertyPads` for PHP class properties (`PROPERTY`; its `$name` gap follows `parameters`, its `=` gap follows `assignments` and is measured as if the names were already aligned), `namedArgPads` for PHP named arguments (`NAMED_ARG`, under `parameters`; a value that opens brackets ends the run, like a multi-line one in the plugin), plus `commentPads`, which shrinks the spaces before a trailing comment by the total growth of the line's gaps, like the plugin's hidden spaces. Pads on one line come right to left, so applying them in order keeps columns valid. The DOM glue below it runs only when `document` exists. It matches signatures with regexes per language (`KINDS`: Go `func ... {` and `interface { ... }`, PHP `function ... {`), so it has no PSI. Assignments are matched per line (`ASSIGN`; `SH_ASSIGN` for shell, which has no space before `=` and so gets a minimum gap of 0) and only when `lang`, taken by `detectLang` from the extension of the file path in the file's header (`[data-testid="rd-diff-file-header"]`; `.sh`, `.bash` and `.zsh` are `sh`), is Go, PHP or shell, because the script runs on every file of a merge request. Keep its grouping rules in step with the plugin's.

## Release

Pushing a `vX.Y.Z` tag runs `.github/workflows/release.yml`: the userscript test, `./gradlew test` and `buildPlugin` with `-PreleaseVersion=X.Y.Z` (without it the version is `0.0.0-dev`), then a GitHub release with the plugin zip, the userscript and an `updatePlugins.xml` that IDEs read as a custom plugin repository. CI does not run `testPhpStorm`, so run it locally before tagging a change that touches PHP.

## Rules

- **Stay inside the project directory.** Never write anything outside the project directory, except `/tmp` (the session scratchpad under `/private/tmp` counts) and Claude's memory files. That includes installing anything system-wide or user-wide, and editing dotfiles. If something outside is needed, ask the user and they will do it. Why: the project must be self-sustainable and contain everything it needs; the user handles anything environment-level themselves.
- **Keep builds contained.** Always `source env.sh` before `./gradlew`: it pins `GRADLE_USER_HOME`, `TMPDIR` and `java.io.tmpdir` to the project, and `gradle.properties` uses the in-process Kotlin compiler so no Kotlin daemon writes to `~/Library` or `$TMPDIR`. Without `env.sh`, Gradle writes to `~/.gradle`. The only external reference is the read-only JDK 25 in GoLand's JBR. Before running anything else that could write elsewhere (`brew install`, `npm -g`, IDE caches in `~`), stop and ask.

## Diff viewers

Side-by-side diff viewers are supported (see `Lifecycle.kt` above). The unified viewer is deliberately not: its document interleaves both versions, so it isn't valid Go or PHP and PSI collection would be wrong. Don't attempt it.

## Fold previews

Editor fragment hints (the preview shown when hovering a collapsed fold, and similar hints painted by `EditorFragmentComponent`) turn folding off while painting. The hidden-space fold regions then show their spaces while the padding inlays stay, so a padded line's trailing comment appears shifted right by the padding. This is a known, accepted limitation: only fold regions can remove text from the view (inlays only add width; custom fold regions, highlighter renderers and the rest either are folds too or don't change layout), and the platform toggles folding without an event.
