@echo off
rem ===========================================================================
rem  Workshop 6 - demarrage de Keycloak 26.8.2 en mode developpement, port 8089
rem  (8080 est pris par le listener Oracle sur ce poste).
rem  Console d'administration : http://localhost:8089/admin  (admin / admin)
rem  Le compte admin initial n'est cree qu'au tout premier demarrage (base H2
rem  de dev dans C:\tools\keycloak-26.8.2\data). Valeurs de demo uniquement.
rem  Java : le JDK 17 du poste suffit pour Keycloak 26.8.2 (teste). Pour un
rem  autre JDK, decommenter la ligne JAVA_HOME (elle ne vaut que pour ce script).
rem ===========================================================================
setlocal
rem set "JAVA_HOME=C:\tools\jdk-21"
set "KC_BOOTSTRAP_ADMIN_USERNAME=admin"
set "KC_BOOTSTRAP_ADMIN_PASSWORD=admin"
cd /d C:\tools\keycloak-26.8.2
call bin\kc.bat start-dev --http-port=8089
endlocal
