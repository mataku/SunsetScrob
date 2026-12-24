---
name: investigate-compose-metrics
description: Investigate per-module Compose compiler metrics in this repo to find low-skippability hotspots and the underlying unstable classes.
disable-model-invocation: true
allowed-tools:
  - Read
  - Glob
  - Grep
  - Bash(./gradlew:*)
  - Bash(find:*)
  - Bash(awk:*)
  - Bash(grep:*)
  - Bash(sed:*)
  - Bash(jq:*)
  - Bash(sort:*)
  - Bash(column:*)
---

# Investigate Compose Metrics

Find the Composables and parameter types whose stability or skippability should improve. Report candidates and a suggested fix; change code only when the user asks.

## 1. Get the reports

```sh
find . -path '*/build/compose_metrics/*-module.json'
```

Every module applying `sunsetscrob.compose` (or `sunsetscrob.android.compose` for `:app`) should appear, next to `<mod>-classes.txt`, `<mod>-composables.csv` and `<mod>-composables.txt` in `build/compose_reports/`.
If any is missing or stale, ask before regenerating; it rebuilds everything and takes several minutes:

```sh
./gradlew clean assembleDebug -PcomposeCompilerReports=true --no-build-cache
```

`clean` and `--no-build-cache` are both needed: a compile task that is up to date or restored from the cache does not run the Compose plugin, so its module gets no report.

## 2. Pick a module

```sh
find . -path '*/build/compose_metrics/*-module.json' -print0 | xargs -0 jq -r '
  "\(input_filename): skippable=\(.skippableComposables)/\(.totalComposables) " +
  "stableArg=\(.knownStableArguments)/\(.totalArguments)"'
```

Do not rank by `effectivelyStableClasses / totalClasses`. The total counts classes that are never a Composable parameter: Metro factories (`*MetroFactory`, `BindsMirror`, `Factory.Impl`), `$serializer` classes, services and the ViewModels themselves.

## 3. Find the cause

Non-skippable Composables (`composable=1`, `skippable=0`):

```sh
awk -F, 'NR>1 && $3=="1" && $4=="0" {print $1"."$2}' <mod>/build/compose_reports/<mod>-composables.csv
```

For each one, read its declaration (`<mod>/src/commonMain/kotlin/`, or `src/main/java` in `:app`), then look up every non-primitive parameter type and the receiver:

```sh
grep -A 20 -E '(stable|unstable) class .*<TypeName> \{' <mod>/build/compose_reports/<mod>-classes.txt
```

The fields marked unstable are the cause.

## 4. Suggest a fix

In order of preference: `ImmutableList<T>` instead of `List<T>`; passing only the data the Composable reads; `@Immutable` on a data class that really is immutable; moving the unstable object behind a lambda.
