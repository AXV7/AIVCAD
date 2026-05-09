@echo off
setlocal
cd /d "%~dp0"
call .\mvnw.cmd compile exec:java -Dexec.mainClass=com.example.aiparamcad.demo.DemoAIInteraction
