@echo off
rem ===========================================================================
rem  Workshop 6 - configuration du realm JobBoardKeycloack (rejouable).
rem  Prerequis : Keycloak demarre sur http://localhost:8089 (start-keycloak.cmd).
rem  Cree ou met a jour :
rem    - realm JobBoardKeycloack
rem    - client candidat-service (confidentiel, standard flow, direct access
rem      grants, service accounts) + roles client user et admin
rem    - client gateway (confidentiel, standard flow, service accounts) ; son
rem      compte de service recoit candidat-service/user
rem    - utilisateurs ahmed (admin + user) et amine (user), mots de passe de
rem      demo non temporaires : ahmed123 / amine123
rem  Ecrit les secrets clients dans secrets.local.txt (ignore par git).
rem  Relancer le script ne provoque pas d'erreur : "already exists" est ignore.
rem ===========================================================================
setlocal EnableDelayedExpansion
set "KCADM=C:\tools\keycloak-26.8.2\bin\kcadm.bat"
set "SERVER=http://localhost:8089"
set "REALM=JobBoardKeycloack"
set "HERE=%~dp0"

echo [1/7] Connexion admin (realm master)
call "%KCADM%" config credentials --server %SERVER% --realm master --user admin --password admin
if errorlevel 1 (
  echo ECHEC : Keycloak est-il demarre sur %SERVER% ?
  exit /b 1
)

echo [2/7] Realm %REALM%
call "%KCADM%" get realms/%REALM% --fields realm >nul 2>&1
if errorlevel 1 (
  call "%KCADM%" create realms -s realm=%REALM% -s enabled=true || exit /b 1
) else (
  echo   realm deja existant
)

echo [3/7] Client candidat-service
call :upsert_client candidat-service "%HERE%clients\candidat-service.json" || exit /b 1
set "CANDIDAT_ID=!CLIENT_UUID!"
for %%r in (user admin) do (
  call "%KCADM%" get clients/!CANDIDAT_ID!/roles/%%r -r %REALM% --fields name >nul 2>&1
  if errorlevel 1 (
    call "%KCADM%" create clients/!CANDIDAT_ID!/roles -r %REALM% -s name=%%r -s "description=Role %%r de candidat-service" || exit /b 1
    echo   role %%r cree
  ) else (
    echo   role %%r deja existant
  )
)

echo [4/7] Client gateway
call :upsert_client gateway "%HERE%clients\gateway.json" || exit /b 1
set "GATEWAY_ID=!CLIENT_UUID!"
rem Le jeton Client Credentials de gateway doit porter candidat-service/user,
rem sinon candidat-service (qui revalide le jeton relaye) repondrait 403.
call "%KCADM%" add-roles -r %REALM% --uusername service-account-gateway --cclientid candidat-service --rolename user || exit /b 1
echo   service-account-gateway : role candidat-service/user

echo [5/7] Utilisateur ahmed (admin + user)
call :upsert_user ahmed Ahmed "Ben Ali" ahmed@example.com ahmed123 || exit /b 1
call "%KCADM%" add-roles -r %REALM% --uusername ahmed --cclientid candidat-service --rolename admin --rolename user || exit /b 1

echo [6/7] Utilisateur amine (user)
call :upsert_user amine Amine "Ben Salah" amine@example.com amine123 || exit /b 1
call "%KCADM%" add-roles -r %REALM% --uusername amine --cclientid candidat-service --rolename user || exit /b 1

echo [7/7] Secrets clients -^> secrets.local.txt (NE PAS COMMITER)
set "CANDIDAT_SECRET="
set "GATEWAY_SECRET="
for /f "usebackq delims=" %%s in (`call "%KCADM%" get clients/!CANDIDAT_ID!/client-secret -r %REALM% --fields value --format csv --noquotes`) do set "CANDIDAT_SECRET=%%s"
for /f "usebackq delims=" %%s in (`call "%KCADM%" get clients/!GATEWAY_ID!/client-secret -r %REALM% --fields value --format csv --noquotes`) do set "GATEWAY_SECRET=%%s"
if not defined CANDIDAT_SECRET exit /b 1
if not defined GATEWAY_SECRET exit /b 1
> "%HERE%secrets.local.txt" (
  echo # Secrets de developpement generes par Keycloak - fichier ignore par git
  echo # token_endpoint=%SERVER%/realms/%REALM%/protocol/openid-connect/token
  echo candidat-service.client_secret=!CANDIDAT_SECRET!
  echo gateway.client_secret=!GATEWAY_SECRET!
)
echo   ecrits dans %HERE%secrets.local.txt
echo Termine.
endlocal
exit /b 0

rem ---------------------------------------------------------------------------
rem :upsert_client <clientId> <fichier json>  -> CLIENT_UUID
rem Cree le client s'il n'existe pas, sinon le met a jour (le secret est conserve).
:upsert_client
set "CLIENT_UUID="
for /f "usebackq delims=" %%i in (`call "%KCADM%" get clients -r %REALM% -q clientId^=%~1 --fields id --format csv --noquotes`) do set "CLIENT_UUID=%%i"
if defined CLIENT_UUID (
  call "%KCADM%" update clients/!CLIENT_UUID! -r %REALM% -f "%~2" || exit /b 1
  echo   client %~1 deja existant : configuration mise a jour
) else (
  for /f "usebackq delims=" %%i in (`call "%KCADM%" create clients -r %REALM% -f "%~2" -i`) do set "CLIENT_UUID=%%i"
  if not defined CLIENT_UUID exit /b 1
  echo   client %~1 cree
)
exit /b 0

rem :upsert_user <username> <prenom> <nom> <email> <mot de passe>
:upsert_user
set "USER_UUID="
for /f "usebackq delims=" %%i in (`call "%KCADM%" get users -r %REALM% -q username^=%~1 -q exact^=true --fields id --format csv --noquotes`) do set "USER_UUID=%%i"
if defined USER_UUID (
  call "%KCADM%" update users/!USER_UUID! -r %REALM% -s enabled=true -s emailVerified=true -s "firstName=%~2" -s "lastName=%~3" -s email=%~4 || exit /b 1
  echo   utilisateur %~1 deja existant : profil mis a jour
) else (
  call "%KCADM%" create users -r %REALM% -s username=%~1 -s enabled=true -s emailVerified=true -s "firstName=%~2" -s "lastName=%~3" -s email=%~4 || exit /b 1
  echo   utilisateur %~1 cree
)
rem Mot de passe non temporaire (pas de --temporary)
call "%KCADM%" set-password -r %REALM% --username %~1 --new-password %~5 || exit /b 1
exit /b 0
