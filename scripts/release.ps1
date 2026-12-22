[CmdletBinding()]
param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$Version,

    [switch]$DryRun
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Invoke-GitQuery {
    param(
        [Parameter(Mandatory = $true)]
        [string[]]$GitArgs
    )

    $prevErrorAction = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $rawOutput = & git @GitArgs 2>&1
        $exitCode = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $prevErrorAction
    }

    $lines = @()
    if ($null -ne $rawOutput) {
        foreach ($item in $rawOutput) {
            $lines += $item.ToString()
        }
    }

    return @{
        ExitCode = $exitCode
        Output   = $lines
    }
}

function Invoke-GitStep {
    param(
        [Parameter(Mandatory = $true)]
        [string]$Description,

        [Parameter(Mandatory = $true)]
        [string[]]$GitArgs
    )

    $formattedArgs = @()
    foreach ($arg in $GitArgs) {
        if ($arg -match '\s') {
            $formattedArgs += ('"' + $arg + '"')
        }
        else {
            $formattedArgs += $arg
        }
    }
    $cmdText = 'git ' + ($formattedArgs -join ' ')

    if ($DryRun) {
        Write-Host ("[DRY-RUN] {0}: {1}" -f $Description, $cmdText) -ForegroundColor Cyan
        return
    }

    Write-Host ("==> {0}: {1}" -f $Description, $cmdText) -ForegroundColor Green
    & git @GitArgs
    $exitCode = $LASTEXITCODE
    if ($exitCode -ne 0) {
        $branchInfo = Invoke-GitQuery -GitArgs @('rev-parse', '--abbrev-ref', 'HEAD')
        $currentBranch = if ($branchInfo.ExitCode -eq 0 -and $branchInfo.Output.Count -gt 0) {
            $branchInfo.Output[0].Trim()
        }
        else {
            'unknown'
        }
        Write-Host ("ERROR: Command failed (exit {0}) on branch '{1}': {2}" -f $exitCode, $currentBranch, $cmdText) -ForegroundColor Red
        exit $exitCode
    }
}

# 1. Validate version strictly (always enforced, even with -DryRun)
$trimmedVersion = $Version.Trim()
if ($trimmedVersion -cnotmatch '^v?([1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)$') {
    Write-Host ("ERROR: Invalid version '{0}'. Expected strict X.Y.Z (or vX.Y.Z) with major >= 1 and no leading zeros." -f $Version) -ForegroundColor Red
    exit 1
}

$major = [int]$Matches[1]
$minor = [int]$Matches[2]
$patch = [int]$Matches[3]

if ($minor -gt 99 -or $patch -gt 99) {
    Write-Host ("ERROR: Minor ({0}) and patch ({1}) must be <= 99 for Android versionCode formula (X * 10000 + Y * 100 + Z)." -f $minor, $patch) -ForegroundColor Red
    exit 1
}

$versionName = "{0}.{1}.{2}" -f $major, $minor, $patch
$tag = "v$versionName"
$versionCode = ($major * 10000) + ($minor * 100) + $patch

Write-Host ""
Write-Host "BoardBuddy Release Plan" -ForegroundColor White
Write-Host "-----------------------" -ForegroundColor White
Write-Host ("  Mode:                   {0}" -f ($(if ($DryRun) { 'DRY RUN (no Git changes)' } else { 'LIVE RELEASE' })))
Write-Host ("  Git tag:                {0}" -f $tag)
Write-Host ("  Windows packageVersion: {0}" -f $versionName)
Write-Host ("  Android versionName:    {0}" -f $versionName)
Write-Host ("  Android versionCode:    {0}" -f $versionCode)
Write-Host ""
Write-Host "Preflight checks:" -ForegroundColor White

$failures = 0

function Report-Check {
    param(
        [Parameter(Mandatory = $true)]
        [bool]$Passed,

        [Parameter(Mandatory = $true)]
        [string]$Message
    )

    if ($Passed) {
        Write-Host ("  [PASS] {0}" -f $Message) -ForegroundColor Green
    }
    elseif ($DryRun) {
        Write-Host ("  [WARN] {0} (would abort real release)" -f $Message) -ForegroundColor Yellow
        $script:failures++
    }
    else {
        Write-Host ("  [FAIL] {0}" -f $Message) -ForegroundColor Red
        $script:failures++
    }
}

# Check 1: Inside a Git work tree and origin remote exists
$inWorkTree = Invoke-GitQuery -GitArgs @('rev-parse', '--is-inside-work-tree')
$originCheck = Invoke-GitQuery -GitArgs @('remote', 'get-url', 'origin')
$isGitRepo = ($inWorkTree.ExitCode -eq 0 -and $inWorkTree.Output.Count -gt 0 -and $inWorkTree.Output[0].Trim() -eq 'true')
if ($isGitRepo -and $originCheck.ExitCode -eq 0) {
    $originUrl = if ($originCheck.Output.Count -gt 0) { $originCheck.Output[0].Trim() } else { '' }
    Report-Check -Passed $true -Message ("Git repository detected with remote 'origin' ({0})" -f $originUrl)
}
else {
    Report-Check -Passed $false -Message "Not inside a Git work tree or remote 'origin' is not configured"
}

# Check 2: Current branch is beta
$branchQuery = Invoke-GitQuery -GitArgs @('rev-parse', '--abbrev-ref', 'HEAD')
$branchName = if ($branchQuery.ExitCode -eq 0 -and $branchQuery.Output.Count -gt 0) {
    $branchQuery.Output[0].Trim()
}
else {
    'unknown'
}
Report-Check -Passed ($branchName -eq 'beta') -Message ("Current branch is '{0}' (expected 'beta')" -f $branchName)

# Check 3: Local main branch exists
$mainRefCheck = Invoke-GitQuery -GitArgs @('show-ref', '--verify', '--quiet', 'refs/heads/main')
Report-Check -Passed ($mainRefCheck.ExitCode -eq 0) -Message "Local branch 'main' exists"

# Check 4: Working tree is clean
$statusQuery = Invoke-GitQuery -GitArgs @('status', '--porcelain')
$dirtyLines = @()
if ($statusQuery.ExitCode -eq 0) {
    foreach ($line in $statusQuery.Output) {
        if (-not [string]::IsNullOrWhiteSpace($line)) {
            $dirtyLines += $line
        }
    }
}
if ($statusQuery.ExitCode -ne 0) {
    Report-Check -Passed $false -Message "Failed to check working tree status via git status --porcelain"
}
elseif ($dirtyLines.Count -eq 0) {
    Report-Check -Passed $true -Message "Working tree is clean"
}
else {
    Report-Check -Passed $false -Message ("Working tree has {0} uncommitted/untracked item(s)" -f $dirtyLines.Count)
}

# Check 5: Tag does not exist locally
$localTagCheck = Invoke-GitQuery -GitArgs @('rev-parse', '--verify', '--quiet', ("refs/tags/{0}" -f $tag))
Report-Check -Passed ($localTagCheck.ExitCode -ne 0) -Message ("Tag '{0}' does not exist locally" -f $tag)

# Check 6: Tag does not exist on origin
$remoteTagCheck = Invoke-GitQuery -GitArgs @('ls-remote', '--exit-code', '--tags', 'origin', ("refs/tags/{0}" -f $tag))
if ($remoteTagCheck.ExitCode -eq 2) {
    Report-Check -Passed $true -Message ("Tag '{0}' does not exist on 'origin'" -f $tag)
}
elseif ($remoteTagCheck.ExitCode -eq 0) {
    Report-Check -Passed $false -Message ("Tag '{0}' already exists on 'origin'" -f $tag)
}
else {
    $errDetail = if ($remoteTagCheck.Output.Count -gt 0) { ($remoteTagCheck.Output -join ' ').Trim() } else { "exit code $($remoteTagCheck.ExitCode)" }
    Report-Check -Passed $false -Message ("Could not verify tag '{0}' on 'origin' ({1})" -f $tag, $errDetail)
}

Write-Host ""

if ($failures -gt 0 -and -not $DryRun) {
    Write-Host ("Aborting release: {0} preflight check(s) failed." -f $failures) -ForegroundColor Red
    exit 1
}

Write-Host "Release steps:" -ForegroundColor White
Invoke-GitStep -Description "Push beta branch" -GitArgs @('push', 'origin', 'beta')
Invoke-GitStep -Description "Switch to main" -GitArgs @('checkout', 'main')
Invoke-GitStep -Description "Fast-forward main from origin" -GitArgs @('pull', '--ff-only', 'origin', 'main')
Invoke-GitStep -Description "Merge beta into main" -GitArgs @('merge', 'beta', '--no-edit')
Invoke-GitStep -Description "Push main branch" -GitArgs @('push', 'origin', 'main')
Invoke-GitStep -Description ("Create annotated tag {0}" -f $tag) -GitArgs @('tag', '-a', $tag, '-m', ("BoardBuddy {0}" -f $tag))
Invoke-GitStep -Description ("Push tag {0}" -f $tag) -GitArgs @('push', 'origin', $tag)
Invoke-GitStep -Description "Switch back to beta" -GitArgs @('checkout', 'beta')

Write-Host ""
if ($DryRun) {
    if ($failures -gt 0) {
        Write-Host ("Dry run complete with {0} preflight warning(s). No Git changes were made." -f $failures) -ForegroundColor Yellow
    }
    else {
        Write-Host "Dry run complete: all preflight checks passed. No Git changes were made." -ForegroundColor Green
    }
}
else {
    Write-Host ("Release {0} pushed! Monitor GitHub Actions workflow 'Release BoardBuddy' for Windows + Android builds and release publishing." -f $tag) -ForegroundColor Green
}

exit 0
