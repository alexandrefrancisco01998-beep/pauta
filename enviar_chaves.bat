@echo off
setlocal DisableDelayedExpansion

set "FICHEIRO=%USERPROFILE%\Desktop\kk.txt"
set "PROJECT=mapasepauta"

if not exist "%FICHEIRO%" (
    echo ERRO: kk.txt nao encontrado.
    pause
    exit /b 1
)

gcloud auth list
if errorlevel 1 (
    echo ERRO na autenticacao do Google Cloud.
    pause
    exit /b 1
)

for /f "usebackq tokens=1,* delims==" %%A in ("%FICHEIRO%") do (
    if not "%%B"=="" (
        > "%TEMP%\%%A.txt" <nul set /p "=%%B"

        gcloud secrets describe "%%A" --project="%PROJECT%" >nul 2>&1

        if errorlevel 1 (
            gcloud secrets create "%%A" --replication-policy="automatic" --data-file="%TEMP%\%%A.txt" --project="%PROJECT%"
        ) else (
            gcloud secrets versions add "%%A" --data-file="%TEMP%\%%A.txt" --project="%PROJECT%"
        )

        if errorlevel 1 (
            del "%TEMP%\%%A.txt" 2>nul
            echo ERRO ao enviar %%A.
            pause
            exit /b 1
        )

        del "%TEMP%\%%A.txt" 2>nul
        echo %%A enviado com sucesso.
    )
)

echo.
echo Processo concluido.
pause