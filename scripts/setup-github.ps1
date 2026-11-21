<#
.SYNOPSIS
    Creates (or updates) the GitHub labels and milestones used by the Lisio repository.

.DESCRIPTION
    Requires the GitHub CLI (https://cli.github.com) logged in with access to the repository:
        winget install --id GitHub.cli
        gh auth login
    Safe to run more than once: existing labels are updated, existing milestones are skipped.

.EXAMPLE
    ./scripts/setup-github.ps1
    ./scripts/setup-github.ps1 -Repo BartoszLubanski/lisio
#>
param(
    [string]$Repo = "BartoszLubanski/lisio"
)

$ErrorActionPreference = "Stop"

if (-not (Get-Command gh -ErrorAction SilentlyContinue)) {
    throw "GitHub CLI (gh) not found. Install it with: winget install --id GitHub.cli"
}

# ---------- labels: name, color (hex without #), description ----------
$labels = @(
    @("feature",          "1D76DB", "New functionality"),
    @("bug",              "D73A4A", "Something does not work as intended"),
    @("tech-debt",        "FBCA04", "Known shortcut or design problem to fix"),
    @("docs",             "0075CA", "Documentation"),
    @("test",             "BFD4F2", "Tests"),
    @("content",          "7B61FF", "Course content"),
    @("ci",               "5319E7", "CI/CD and tooling"),
    @("i18n",             "C2E0C6", "Localization and language support"),
    @("chore",            "EDEDED", "Maintenance"),
    @("size:S",           "C5DEF5", "Up to half a day"),
    @("size:M",           "84B6EB", "1-3 days"),
    @("size:L",           "1D4F91", "More than 3 days"),
    @("platform:android", "3DDC84", "Android-specific"),
    @("platform:ios",     "999999", "iOS-specific"),
    @("platform:desktop", "0E8A16", "Desktop-specific"),
    @("platform:web",     "F9D0C4", "Web-specific"),
    @("ready-for-agent",  "0E8A16", "Clear acceptance criteria; the AI agent may work on it"),
    @("proposed",         "D4C5F9", "Suggested by the agent; needs the maintainer's decision")
)

foreach ($l in $labels) {
    Write-Host "Label: $($l[0])"
    gh label create $l[0] --repo $Repo --color $l[1] --description $l[2] --force | Out-Null
}

# ---------- remove GitHub default labels we do not use ----------
$unused = @("enhancement", "documentation", "good first issue", "help wanted", "invalid", "question", "duplicate", "wontfix", "accessibility")
$current = gh label list --repo $Repo --limit 200 --json name --jq ".[].name"
foreach ($name in $unused) {
    if ($current -contains $name) {
        Write-Host "Removing default label: $name"
        gh label delete $name --repo $Repo --yes | Out-Null
    }
}

# ---------- milestones (roadmap stages) ----------
$milestones = @(
    @("Stage 0: Foundations",                  "Repository, conventions, CI, English docs"),
    @("Stage 1: Upgrades & data safety",       "Kotlin/Compose upgrade, stable content IDs, state migrations, AI behind a feature flag"),
    @("Stage 2: Desktop",                      "JVM desktop target, desktop services, wide layouts, installers"),
    @("Stage 3: Architecture & local database","LessonEngine, async repositories, ViewModels, SQLDelight"),
    @("Stage 4: Web",                          "Wasm target, web services, GitHub Pages demo"),
    @("Stage 5: Account & sync",               "Auth, cloud sync, account deletion, crash reporting"),
    @("Stage 6: Android release",              "Store listing, R8, accessibility, Google Play release"),
    @("Stage 7: iOS",                          "Xcode project, speech recognition, App Store"),
    @("Stage 8: Better learning & content",    "Grammar production, listening-first stories, checkpoints, images, A2"),
    @("Stage 9: AI",                           "AI proxy, structured feedback, AI and learning engine integration")
)

$existing = gh api "repos/$Repo/milestones?state=all&per_page=100" --jq ".[].title"

foreach ($m in $milestones) {
    if ($existing -contains $m[0]) {
        Write-Host "Milestone exists: $($m[0])"
        continue
    }
    Write-Host "Milestone: $($m[0])"
    gh api "repos/$Repo/milestones" -f "title=$($m[0])" -f "description=$($m[1])" | Out-Null
}

Write-Host "Done."
