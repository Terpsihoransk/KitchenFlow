param(
    [string]$RepoRoot = (Split-Path -Parent $PSScriptRoot)
)

$ErrorActionPreference = 'Stop'
$errors = New-Object System.Collections.Generic.List[string]
$notes = New-Object System.Collections.Generic.List[string]

function Add-Error([string]$message) { $errors.Add($message) }
function Add-Note([string]$message) { $notes.Add($message) }

$projectId = $null
$googleServices = Join-Path $RepoRoot 'android\app\google-services.json'
$firebaserc = Join-Path $RepoRoot 'android\.firebaserc'
$gradleProperties = Join-Path $RepoRoot 'android\gradle.properties'

if (-not (Test-Path $googleServices)) {
    Add-Error 'Missing android/app/google-services.json'
} else {
    try {
        $config = Get-Content $googleServices -Raw | ConvertFrom-Json
        $projectId = $config.project_info.project_id
        if ([string]::IsNullOrWhiteSpace($projectId)) {
            Add-Error 'project_info.project_id is empty'
        }

        $androidClients = @($config.client) |
            Where-Object { $_.client_info.android_client_info.package_name -eq 'ru.kitchenflow' }
        if ($androidClients.Count -eq 0) {
            Add-Error 'No Android client for package ru.kitchenflow'
        } else {
            $appId = $androidClients[0].client_info.mobilesdk_app_id
            if ($appId -notmatch '^1:\d+:android:') {
                Add-Error 'mobilesdk_app_id does not look like a Firebase Android app id'
            }
            $apiKey = $androidClients[0].api_key |
                Where-Object { -not [string]::IsNullOrWhiteSpace($_.current_key) } |
                Select-Object -First 1
            if ($null -eq $apiKey) {
                Add-Error 'No current API key for ru.kitchenflow'
            }
        }

        if (-not [string]::IsNullOrWhiteSpace($projectId)) {
            Add-Note "Firebase project: $projectId"
        }
    } catch {
        Add-Error "Cannot parse google-services.json: $($_.Exception.Message)"
    }
}

if (-not (Test-Path $firebaserc)) {
    Add-Error 'Missing android/.firebaserc'
} else {
    try {
        $rc = Get-Content $firebaserc -Raw | ConvertFrom-Json
        $rcProject = $rc.projects.default
        if ([string]::IsNullOrWhiteSpace($rcProject)) {
            Add-Error '.firebaserc has no default project'
        } elseif ($rcProject -eq 'kitchenflow-demo') {
            Add-Error '.firebaserc still points to kitchenflow-demo'
        } elseif ($projectId -and $rcProject -ne $projectId) {
            Add-Error ".firebaserc points to $rcProject, google-services.json points to $projectId"
        }
    } catch {
        Add-Error "Cannot parse .firebaserc: $($_.Exception.Message)"
    }
}

if (Test-Path $gradleProperties) {
    $webClientLine = Get-Content $gradleProperties |
        Where-Object { $_ -match '^\s*KITCHENFLOW_WEB_CLIENT_ID\s*=' } |
        Select-Object -First 1
    if ($null -eq $webClientLine) {
        Add-Note 'KITCHENFLOW_WEB_CLIENT_ID is not set; Google sign-in stays disabled'
    } else {
        $webClientId = ($webClientLine -split '=', 2)[1].Trim()
        if ($webClientId -notmatch '^[0-9]+-[a-z0-9]+\.apps\.googleusercontent\.com$') {
            Add-Error 'KITCHENFLOW_WEB_CLIENT_ID does not look like a Web OAuth client ID'
        } else {
            Add-Note "Web Client ID: $webClientId"
        }
    }
} else {
    Add-Error 'Missing android/gradle.properties'
}

Write-Host 'Firebase config check'
foreach ($note in $notes) {
    Write-Host "  - $note"
}

if ($errors.Count -gt 0) {
    Write-Host 'Problems:'
    foreach ($errorItem in $errors) {
        Write-Host "  - $errorItem"
    }
    exit 1
}

Write-Host 'OK'
exit 0
