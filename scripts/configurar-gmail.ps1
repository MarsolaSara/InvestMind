Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $PSScriptRoot
$envPath = Join-Path $root '.env'
$envExamplePath = Join-Path $root '.env.example'

if (-not (Test-Path $envPath)) {
    Copy-Item $envExamplePath $envPath
}

$email = (Read-Host 'Gmail que enviará os códigos').Trim().ToLowerInvariant()
if ($email -notmatch '^[^\s@]+@gmail\.com$') {
    throw 'Informe um endereço válido do Gmail.'
}

Write-Host 'Use uma senha de app do Google, não a senha normal da conta.'
$securePassword = Read-Host 'Senha de app (16 caracteres)' -AsSecureString
$passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR(
    $securePassword
)

try {
    $appPassword = [Runtime.InteropServices.Marshal]::PtrToStringBSTR(
        $passwordPointer
    ) -replace '\s', ''
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
}

if ($appPassword -notmatch '^[A-Za-z0-9]{16}$') {
    throw 'A senha de app deve ter 16 caracteres. Gere uma em myaccount.google.com/apppasswords.'
}

$settings = [ordered]@{
    SMTP_HOST              = 'smtp.gmail.com'
    SMTP_PORT              = '587'
    SMTP_USERNAME          = $email
    SMTP_PASSWORD          = $appPassword
    SMTP_AUTH              = 'true'
    SMTP_STARTTLS          = 'true'
    SMTP_STARTTLS_REQUIRED = 'true'
    SMTP_FROM              = $email
}

$lines = [System.Collections.Generic.List[string]]::new()
$lines.AddRange([string[]][IO.File]::ReadAllLines($envPath))

foreach ($entry in $settings.GetEnumerator()) {
    $keyPattern = '^\s*' + [Regex]::Escape($entry.Key) + '='
    $updated = $false

    for ($index = 0; $index -lt $lines.Count; $index++) {
        if ($lines[$index] -match $keyPattern) {
            $lines[$index] = "$($entry.Key)=$($entry.Value)"
            $updated = $true
            break
        }
    }

    if (-not $updated) {
        $lines.Add("$($entry.Key)=$($entry.Value)")
    }
}

$utf8WithoutBom = [Text.UTF8Encoding]::new($false)
[IO.File]::WriteAllLines($envPath, $lines, $utf8WithoutBom)
$appPassword = $null

Push-Location $root
try {
    docker compose up --build -d --wait backend
    if ($LASTEXITCODE -ne 0) {
        throw 'Não foi possível reiniciar o backend.'
    }
} finally {
    Pop-Location
}

Write-Host ''
Write-Host 'Gmail configurado. Use "Reenviar código" na tela de confirmação.'
Write-Host 'Se o Google recusar o login, confirme que a conta possui 2FA e que a senha é uma senha de app.'
