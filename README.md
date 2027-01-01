# TFG-RouteMaster


[Routemaster](https://routemaster.mariomartinmorilla.es)

## Descripción
Herramienta web interactiva para planificar rutas de viaje en coche. Permite a los usuarios calcular trayectos eficientes entre origen, destino y puntos intermedios, optimizando rutas con información adicional como gasolineras cercanas, pronósticos meteorológicas y preferencias personalizadas del vehículo (tipo de combustible, etiqueta medioambiental, marcas favoritas).

La motivación surge de la necesidad de soluciones digitales para movilidad sostenible y segura, integrando APIs externas como Google Maps y Precioil, con despliegue en la nube (AWS).

## Características Principales
- **Cálculo de Rutas**: Trayectos optimizados con puntos intermedios opcionales.
- **Información Adicional**: Gasolineras en el recorrido, condiciones meteorológicas y opciones personalizadas.
- **Interfaz Interactiva**: Buscador y Mapas visuales con marcadores.
- **APIs Integradas**: Google (Drirections, Geocode, Weahter), Precioil (precios de combustible), Openweathermap (tiempo en las paradas de la ruta).
- **Despliegue en Nube**: Backend en AWS Lambda, BD en RDS.
- **Seguridad**: Autenticación con JWT y protección de APIs.

## Tecnologías Utilizadas
- **Backend**: Spring Boot (Java), JPA, MySQL/RDS, H2 for Tests Database.
- **Frontend**: Angular (TypeScript), RxJS, Google Maps API.
- **Despliegue**: Docker, Jenkins, VPS, Cloudflare
- **Herramientas**: Git, GitHub, Maven, Node.js.

## Arquitectura de Despliegue (Self-Hosted)
El proyecto utiliza una infraestructura alojada de forma independiente:
- Host Principal (Mini PC): Ejecuta los contenedores Docker (Frontend, Backend, Base de Datos y Jenkins).
- Nodo de Acceso (VPS en Alemania): Actúa como proxy inverso con Caddy, gestionando las peticiones HTTPS públicas y sirviendo los certificados SSL.
- Red Segura: El VPS y el Mini PC se comunican a través de una red privada virtual cifrada (Tailscale), evitando exponer los puertos del servidor local directamente a internet y esquivando bloqueos perimetrales.
- Aislamiento de la demo: solo se publica el frontend, donde Nginx limita las peticiones de cada visitante antes de pasarlas a la API. El backend y la base de datos viven en una red interna de Docker sin acceso a Internet ni a la red local: la única salida, el contenedor `salida`, solo conecta con Google, OpenWeather y Precioil.
- Gestión DNS (Cloudflare): Administración de dominios y resolución DNS. El tráfico se dirige estratégicamente hacia el VPS mediante registros A para eludir posibles bloqueos de ISP en España.

## Instalación y Configuración
1. **Clona el repositorio**: `git clone https://github.com/IHoracio/TFG-RouteMaster.git`

2. **Moverte al diectorio creado**: `cd TFG-RouteMaster`

3. **Backend (Spring Boot)**:
   - Configura MySQL local o AWS RDS. (No es necesario cread la BD y sus tablas, ya que spring boot se puede encargar de hacerlo)
   - Muevete al backend `cd backend`
   - Ejecuta: `mvn spring-boot:run` (Intalar maven si no lo tienes)

4. **Frontend (Angular)**:
   - Instala dependencias: `npm install` (Instalar node.js si no lo tienes)
   - Ejecuta: `ng serve`
   - Abre en `http://localhost:4200`

5. **APIs**: Obtén claves de Google, Openweathermap y configúralas en `backend/src/main/resources/application.properties` dentro del backend y `frontend/src/environments/environment.ts` en el frontend.
   
   Tienes de ejemplo el `backend/src/main/resources/application-example.txt` y `frontend/src/environments/environment-example.txt`

6. (Opcional) Si en ademas de ejecutarlo en local, quieres tenerlo desplegado com yo lo hize, en el backlog tienes toda la documentacion correspondiente para realizarlo.

## Uso
- (Opcional) Regístrate y configura preferencias de vehículo.
- Ingresa origen/destino, calcula ruta.
- Visualiza gasolineras y clima en el mapa.
- Comparte la ruta creada.
- (Necesitas tener sesion iniciada) Guardala como favorita 

## Licencia
Este proyecto es para fines educativos.

---
**Proyecto desarrollado inicialmente en equipo (4 personas, incluyéndome) durante mi formacion en Metrica, una duracion de mes y medio, y continuado de forma individual para el TFG, cumpliendo los siguientes nuevos objetivos [Backlog Sprint](https://github.com/users/IHoracio/projects/2).**  
