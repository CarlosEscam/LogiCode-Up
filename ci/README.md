# Pruebas automáticas y CI de LogiCode

En GitHub corren solas con cada push a `main` y con cada pull request ([.github/workflows](../.github/workflows)). Los workflows solo llaman a `ci/ci-local.mjs`, así que en el PC se corre exactamente lo mismo.

Requisitos para correrlas en el PC: Docker Desktop encendido y Node 22 o más nuevo. No hace falta instalar Java, Maven, Semgrep ni Trivy: cada etapa corre en una imagen de Docker con versión fija.

```
node ci/ci-local.mjs              # todas las etapas, en orden
node ci/ci-local.mjs backend      # una sola: lint | backend | frontend | seguridad
```

| Etapa | Qué hace | Puerta (si no se cumple, termina en FALLA) | Workflow |
| --- | --- | --- | --- |
| `lint` | oxlint en la interfaz; valida `docker-compose.yml` solo, con el archivo del piloto y con el de Brevo | 0 advertencias y 0 errores; los tres compose válidos | `ci.yml` |
| `backend` | `mvn verify`: pruebas unitarias, de arquitectura (ArchUnit) y de integración con PostgreSQL real (Testcontainers), incluida la de contrato; informe de JaCoCo | Todas en verde; cobertura mínima de `backend/pom.xml` | `ci.yml` |
| `frontend` | Vitest, incluida la prueba de contrato, y construcción de Vite | Todas en verde; la construcción termina | `ci.yml` |
| `seguridad` | Semgrep sobre el código, Dockerfiles, Nginx y compose; Trivy sobre dependencias, secretos y configuración del repositorio y sobre las imágenes `logicode-backend` y `logicode-frontend` | 0 hallazgos ERROR de Semgrep; 0 HIGH o CRITICAL de Trivy salvo los justificados en [.trivyignore.yaml](../.trivyignore.yaml) | `ci-security.yml` (también cada lunes) |

Si una etapa falla, las siguientes no corren. El informe de cobertura queda en `backend/target/site/jacoco/index.html` y el de Semgrep en `ci/resultados/semgrep.json`. La primera vez tarda más porque descarga las imágenes; después Maven, npm y la base de Trivy quedan en los volúmenes `logicode-ci-m2`, `logicode-ci-node` y `logicode-ci-trivy`. Si las imágenes `logicode-backend` y `logicode-frontend` no existen, la etapa `seguridad` las construye.

## Contrato de la API

`ci/openapi.json` es el contrato que publica el backend. `LogiCodeApplicationIT` comprueba que el backend publique exactamente ese, y `frontend/src/test/contrato.test.js` que cada llamada de la interfaz exista en él. Si un cambio de la API es a propósito, se regenera con `mvn verify -Dlogicode.contrato.actualizar=true` (en `backend/`) y se revisa el diff.

## Variables

- `LOGICODE_CI_DOCKER_ARGS` agrega argumentos a cada `docker run` (por ejemplo un proxy de la red). En un PC normal se deja vacía.
- `LOGICODE_SEMGREP_REGLAS` cambia las reglas de Semgrep (por defecto `p/java p/javascript p/secrets p/dockerfile p/docker-compose`).
