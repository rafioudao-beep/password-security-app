# Définir le répertoire courant
$BaseDir = Split-Path -Parent $MyInvocation.MyCommand.Path

# Chemins des dépendances
$LibDir = "$BaseDir\lib"
$JavaFXLib = "$LibDir\javafx-sdk-17.0.18\lib"
$MaterialFX = "$LibDir\materialfx-11.17.0.jar"
$IkonliCore = "$LibDir\ikonli-core-12.3.1.jar"
$IkonliJavaFX = "$LibDir\ikonli-javafx-12.3.1.jar"
$IkonliFontAwesome = "$LibDir\ikonli-fontawesome5-pack-12.3.1.jar"

# Construire le classpath de compilation
$CompileCP = "src;$MaterialFX;$IkonliCore;$IkonliJavaFX;$IkonliFontAwesome"

# Compiler le code Java
Write-Host "📦 Compilation..." -ForegroundColor Cyan
javac -d bin -cp $CompileCP src/app/**/*.java

# Copier les ressources (views, styles, images)
Write-Host "📋 Copie des ressources..." -ForegroundColor Cyan
Copy-Item -Path 'resources/app/*' -Destination 'bin/app/' -Recurse -Force

# Construire le classpath d'exécution
$RuntimeCP = "bin;$MaterialFX;$IkonliCore;$IkonliJavaFX;$IkonliFontAwesome"

# Lancer l'app
Write-Host "🚀 Lancement de l'application..." -ForegroundColor Green
java --module-path "$JavaFXLib" --add-modules javafx.controls,javafx.fxml -cp "$RuntimeCP" app.MainApp
