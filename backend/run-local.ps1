param(
	[string]$EnvFile = (Join-Path $PSScriptRoot '.env'),
	[string]$AdminEmails = ''
)

if (-not (Test-Path -LiteralPath $EnvFile -PathType Leaf)) {
	throw "Environment file was not found: $EnvFile. Copy .env.example to .env and fill in the Google OAuth values."
}

$settings = @{}
foreach ($line in Get-Content -LiteralPath $EnvFile) {
	$trimmedLine = $line.Trim()
	if (-not $trimmedLine -or $trimmedLine.StartsWith('#')) {
		continue
	}

	if ($trimmedLine -notmatch '^([A-Za-z_][A-Za-z0-9_]*)=(.*)$') {
		throw "Invalid environment-file entry; expected KEY=VALUE."
	}

	$key = $Matches[1]
	$value = $Matches[2].Trim()
	if ($value.Length -ge 2 -and $value.StartsWith('"') -and $value.EndsWith('"')) {
		$value = $value.Substring(1, $value.Length - 2).Replace('\"', '"').Replace('\\', '\')
	}
	$settings[$key] = $value
}

foreach ($key in @('GOOGLE_CLIENT_ID', 'GOOGLE_CLIENT_SECRET')) {
	if ([string]::IsNullOrWhiteSpace($settings[$key])) {
		throw "The environment file must define $key."
	}
}

$redirectUri = $settings['GOOGLE_REDIRECT_URI']
if ([string]::IsNullOrWhiteSpace($redirectUri)) {
	$redirectUri = 'http://localhost:5173/login/oauth2/code/google'
}
if ($redirectUri -notmatch '^http://localhost:\d+/login/oauth2/code/google$') {
	throw 'GOOGLE_REDIRECT_URI must be a localhost callback ending in /login/oauth2/code/google.'
}

$configuredAdmins = $AdminEmails
if ([string]::IsNullOrWhiteSpace($configuredAdmins)) {
	$configuredAdmins = $settings['ADMIN_EMAILS']
}
$adminEmailList = @($configuredAdmins -split ',' | ForEach-Object { $_.Trim() } | Where-Object { $_ })
if ($adminEmailList.Count -eq 0) {
	throw 'Set ADMIN_EMAILS in the environment file or pass -AdminEmails with at least one administrator email.'
}

$env:GOOGLE_CLIENT_ID = $settings['GOOGLE_CLIENT_ID']
$env:GOOGLE_CLIENT_SECRET = $settings['GOOGLE_CLIENT_SECRET']
$env:GOOGLE_REDIRECT_URI = $redirectUri
$env:ADMIN_EMAILS = $adminEmailList -join ','
$env:OUTREACH_DEPARTMENT_ID = $settings['OUTREACH_DEPARTMENT_ID']

& .\mvnw.cmd spring-boot:run
if ($LASTEXITCODE -ne 0) {
	exit $LASTEXITCODE
}
