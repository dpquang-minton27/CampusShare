# Optional, run from repository root AFTER committing the functional fix.
# Untrack temporary files while preserving their local copies.
$ErrorActionPreference = 'Stop'
$tracked = & git ls-files
if ($LASTEXITCODE -ne 0) { throw 'Run this script inside the CampusShare Git repository.' }
$stale = $tracked | Where-Object {
    $_ -match '\.before-firebase-p0\.bak$' -or
    $_ -match '^CampusShare_fix_.*\.patch$' -or
    $_ -eq '.idea/appInsightsSettings.xml' -or
    $_ -eq 'app/google-services.json'
}
foreach ($item in $stale) {
    & git rm --cached -- $item
    if ($LASTEXITCODE -ne 0) { throw "Cannot untrack $item" }
}
Write-Host "Untracked $($stale.Count) temporary/config files; working copies retained."
