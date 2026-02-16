# Définir le répertoire courant
$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path

# Chemins des dépendances
$start_line:5
$LibDir = "$BaseDir\lib"
$JavaFXLib = "$LibDir\javafx-sdk-17.0.18\lib"

# Construire le classpath de compilation
$start_line:13
$CompileCP = "src"

# Compiler le code Java
Write-Host "Compilation..." -ForegroundColor Cyan
javac -d bin -cp $CompileCP src/app/**/*.java

# Copier les ressources (views, styles, images)
Write-Host "Copie des ressources..." -ForegroundColor Cyan
Copy-Item -Path 'resources/app/*' -Destination 'bin/app/' -Recurse -Force

# Construire le classpath d'exécution
$start_line:24
$RuntimeCP = "bin"

# Lancer l'app
Write-Host "Lancement de l'application..." -ForegroundColor Green
java --module-path "$JavaFXLib" --add-modules javafx.controls,javafx.fxml -cp "$RuntimeCP" app.MainApp
