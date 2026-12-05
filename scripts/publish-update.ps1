# Pubblica una nuova versione di MyGym: telefono e orologio la scaricano da soli.
#
#   .\scripts\publish-update.ps1 -Notes "Novità di questa versione"
#   .\scripts\publish-update.ps1 -NoBump      # ripubblica la versione attuale senza incrementarla
#
# Gli APK finiscono nel branch "updates" del repository pubblico MyGym (il codice resta su main).
# Il branch contiene sempre un solo commit con l'ultima versione, per non far crescere il repository.
# La cartella di lavoro e' ..\MyGym-updates, separata dal progetto.

param(
    [string]$Notes = "",
    [switch]$NoBump
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$repo = "mmura94/MyGym"
$branch = "updates"
$updates = Join-Path (Split-Path -Parent $root) "MyGym-updates"
$propsFile = Join-Path $root "gradle.properties"
$utf8 = New-Object System.Text.UTF8Encoding($false)

# 1. Versione
$props = [IO.File]::ReadAllText($propsFile)
$code = [int]([regex]::Match($props, "mygym\.versionCode=(\d+)").Groups[1].Value)
$name = [regex]::Match($props, "mygym\.versionName=([\d.]+)").Groups[1].Value
if (-not $NoBump) {
    $code++
    $parts = $name.Split(".")
    $name = "$($parts[0]).$([int]$parts[1] + 1)"
    $props = [regex]::Replace($props, "mygym\.versionCode=\d+", "mygym.versionCode=$code")
    $props = [regex]::Replace($props, "mygym\.versionName=[\d.]+", "mygym.versionName=$name")
    [IO.File]::WriteAllText($propsFile, $props, $utf8)
}
Write-Host "Versione $name ($code)"

# 2. Build
Push-Location $root
& .\gradlew.bat :app:assembleRelease :wear:assembleRelease --no-parallel --console=plain -q
if ($LASTEXITCODE -ne 0) { Pop-Location; throw "Build non riuscita" }
Pop-Location
$phone = Join-Path $root "app\build\outputs\apk\release\app-release.apk"
$wear = Join-Path $root "wear\build\outputs\apk\release\wear-release.apk"
New-Item -ItemType Directory -Force (Join-Path $root "dist") | Out-Null
Copy-Item $phone (Join-Path $root "dist\MyGym-telefono.apk") -Force
Copy-Item $wear (Join-Path $root "dist\MyGym-orologio.apk") -Force

# 3. Repository degli aggiornamenti
if (-not (Test-Path (Join-Path $updates ".git"))) {
    New-Item -ItemType Directory -Force $updates | Out-Null
    git -C $updates init -b $branch -q
    git -C $updates remote add origin "https://github.com/$repo.git"
}
Copy-Item $phone (Join-Path $updates "mygym-telefono.apk") -Force
Copy-Item $wear (Join-Path $updates "mygym-orologio.apk") -Force

function Get-Entry($file, $remoteName) {
    [ordered]@{
        versionCode = $code
        versionName = $name
        url         = "https://raw.githubusercontent.com/$repo/$branch/$remoteName"
        sha256      = (Get-FileHash $file -Algorithm SHA256).Hash.ToLower()
        size        = (Get-Item $file).Length
    }
}
$manifest = [ordered]@{
    notes = $Notes
    phone = Get-Entry (Join-Path $updates "mygym-telefono.apk") "mygym-telefono.apk"
    wear  = Get-Entry (Join-Path $updates "mygym-orologio.apk") "mygym-orologio.apk"
}
[IO.File]::WriteAllText((Join-Path $updates "latest.json"), ($manifest | ConvertTo-Json -Depth 4), $utf8)
[IO.File]::WriteAllText((Join-Path $updates "README.md"), "# MyGym - aggiornamenti`n`nBranch con le build scaricate automaticamente dalle app (il codice e' su main). Ultima versione: $name ($code).`n", $utf8)

# 4. Un solo commit con l'ultima versione
git -C $updates checkout -q --orphan publish
git -C $updates add -A
git -C $updates commit -q -m "MyGym $name ($code)"
if (git -C $updates rev-parse --verify --quiet $branch) { git -C $updates branch -q -D $branch }
git -C $updates branch -q -m $branch
git -C $updates push -q -f origin "${branch}:${branch}"
if ($LASTEXITCODE -ne 0) { throw "Push non riuscito verso https://github.com/$repo (branch $branch)" }
Write-Host "Pubblicata MyGym $name ($code): telefono e orologio la troveranno al prossimo avvio."
