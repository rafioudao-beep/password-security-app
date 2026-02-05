# Compiler le code Java
Write-Host "📦 Compilation..." -ForegroundColor Cyan
javac -d bin -cp src src/app/**/*.java

# Copier les ressources (views, styles, images)
Write-Host "📋 Copie des ressources..." -ForegroundColor Cyan
Copy-Item -Path 'resources/app/*' -Destination 'bin/app/' -Recurse -Force

# Lancer l'app
Write-Host "🚀 Lancement de l'application..." -ForegroundColor Green
java --module-path 'c:\javafx\javafx-sdk-17.0.18\lib' --add-modules javafx.controls,javafx.fxml -cp 'bin' 'app.MainApp'
