/**
 * Entorno de DESARROLLO.
 *
 * Angular sustituye `environment.ts` por este archivo al compilar con la
 * configuración `development` (`ng serve` y `ng build --configuration development`),
 * según el `fileReplacements` declarado en angular.json.
 *
 * Puerto 8090: Docker (proyecto retailmind) ocupa el 8080 y el 8081 en la
 * máquina de desarrollo. El backend lee ese mismo puerto de `server.port`
 * en application.properties, parametrizable con la variable SERVER_PORT.
 */
export const environment = {
  production: false,
  apiUrl: 'http://localhost:8090/api',
};
