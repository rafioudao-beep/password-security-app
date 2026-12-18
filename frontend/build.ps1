# Compile and launch the JavaFX frontend (the Flask API must be running).
$ErrorActionPreference = "Stop"

# Work from the script's directory
$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $BaseDir

# JavaFX SDK location (override with the JAVAFX_LIB environment variable)
$JavaFXLib = if ($env:JAVAFX_LIB) { $env:JAVAFX_LIB } else { "$BaseDir\lib\javafx-sdk-17.0.18\lib" }
if (-not (Test-Path "$JavaFXLib\javafx.controls.jar")) {
    Write-Host "JavaFX SDK introuvable dans $JavaFXLib" -ForegroundColor Red
    exit 1
}

# Compile every Java source file
Write-Host "Compilation..." -ForegroundColor Cyan
$Sources = Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
javac -d bin --module-path "$JavaFXLib" --add-modules javafx.controls,javafx.fxml $Sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

# Copy resources (views, styles, images)
Write-Host "Copie des ressources..." -ForegroundColor Cyan
New-Item -ItemType Directory -Force -Path bin/app | Out-Null
Copy-Item -Path 'resources/app/*' -Destination 'bin/app/' -Recurse -Force

# Launch the application
Write-Host "Lancement de l'application..." -ForegroundColor Green
java --module-path "$JavaFXLib" --add-modules javafx.controls,javafx.fxml -cp bin app.MainApp
