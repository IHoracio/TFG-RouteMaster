pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        skipDefaultCheckout() // the Checkout stage does it, once the workspace is clean
    }

    triggers {
        githubPush()
        // Once a month even if nothing changed: that's how the security fixes of the base images get here.
        cron('TZ=Europe/Madrid\nH 5 1 * *')
    }

    // -------------------------------------------------------------------------
    // ENVIRONMENT VARIABLES
    // -------------------------------------------------------------------------
    environment {
        GOOGLE_KEY = credentials('google-api-key')
        GOOGLE_KEY_FRONTEND = credentials('google-api-key-frontend')
        OPENWEATHER_KEY = credentials('openweather-api-key')
        COOKIE_AUTH_SECRET_KEY = credentials('auth-secret-key')
        DB_USER = credentials('database-user')
        DB_PASSWORD = credentials('database-passwd')
    }

    stages {
        // -------------------------------------------------------------------------
        // STAGE 1: CHECKOUT
        // -------------------------------------------------------------------------
        stage('Checkout') {
            steps {
                // The test containers write as root, and Jenkins can't delete what they leave behind.
                sh 'docker run --rm -v "${WORKSPACE}:/workspace" alpine find /workspace -mindepth 1 -delete'
                git branch: 'main', url: 'https://github.com/IHoracio/TFG-RouteMaster.git'
            }
        }

        // -------------------------------------------------------------------------
        // STAGE 2: PREPARE FRONTEND ENVIRONMENT
        // -------------------------------------------------------------------------
        stage('Inject Frontend Secrets') {
            steps {
                sh '''
                    echo "Injecting Google Maps API Key into Angular environment.prod.ts..."
                    # We use sed to replace the placeholder with the actual Jenkins credential
                    sed -i "s|\\\${GOOGLE_KEY_FRONTEND}|${GOOGLE_KEY_FRONTEND}|g" frontend/src/environments/environment.prod.ts
                '''
            }
        }

        // -------------------------------------------------------------------------
        // STAGE 3: BACKEND TESTS
        // -------------------------------------------------------------------------
        stage('Backend Tests (Spring Boot)') {
            steps {
                sh '''
                    echo "Running Spring Boot tests..."
                    # Remove --dns and use --network host for direct internet access
                    docker run --rm \
                        --network host \
                        -v "${WORKSPACE}/backend:/app" \
                        -v maven-cache:/root/.m2 \
                        -w /app \
                        maven:3.9.6-eclipse-temurin-21-alpine \
                        mvn test
                '''
            }
        }

        // -------------------------------------------------------------------------
        // STAGE 4: FRONTEND TESTS
        // -------------------------------------------------------------------------
        stage('Frontend Tests (Angular)') {
            steps {
                sh '''
                    echo "Explicitly pulling Node image to track progress..."
                    docker pull node:24-alpine

                    echo "Running Angular tests..."

                    cat << 'EOF' > frontend/run-tests.sh
#!/bin/sh
# set -ex makes Jenkins print every executed command. This helps trace where it hangs.
set -ex

echo "=== Installing Chromium and system dependencies ==="
apk add --no-cache chromium nss freetype harfbuzz ca-certificates ttf-freefont

echo "=== Configuring Chromium wrapper ==="
echo '#!/bin/sh' > /usr/bin/chromium-wrapper
# It is CRITICAL to add --disable-dev-shm-usage so Chrome doesn't freeze inside Docker
echo 'exec /usr/bin/chromium-browser --no-sandbox --disable-gpu --disable-dev-shm-usage "$@"' >> /usr/bin/chromium-wrapper
chmod +x /usr/bin/chromium-wrapper
export CHROME_BIN=/usr/bin/chromium-wrapper

echo "=== Installing NPM packages ==="
npm ci

echo "=== Running Angular tests ==="
npx ng test --watch=false --browsers=ChromeHeadless
EOF

                    chmod +x frontend/run-tests.sh

                    # Remove --network routemaster-net and --dns. 
                    # Use --network host so the container directly uses the host machine's network and DNS.
                    docker run --rm \
                        --network host \
                        -v "${WORKSPACE}/frontend:/app" \
                        -w /app \
                        node:24-alpine \
                        /app/run-tests.sh

                    rm frontend/run-tests.sh
                '''
            }
        }

        // -------------------------------------------------------------------------
        // STAGE 5: DEPLOYMENT (CD)
        // -------------------------------------------------------------------------
        stage('Deploy via Docker Compose') {
            steps {
                sh '''
                    set +x # the next lines handle credentials
                    set -eu

                    # Compose reads the credentials from the environment, so no .env file is written.
                    # They may contain carriage returns or spaces.
                    for name in DB_USER DB_PASSWORD GOOGLE_KEY OPENWEATHER_KEY COOKIE_AUTH_SECRET_KEY; do
                        export "$name=$(printenv "$name" | tr -d '\r\n ')"
                    done
                    set -x

                    demo="routemaster-db routemaster-salida routemaster-backend routemaster-frontend"
                    image=routemaster-cicd-routemaster

                    # Keep the images that are running now, to go back to them if the new ones don't start.
                    for service in salida backend frontend; do
                        docker tag "$(docker inspect -f '{{.Image}}' "routemaster-$service")" "$image-$service:anterior" || true
                    done

                    # Build before touching anything: if it fails, the current version keeps running.
                    # --pull brings the security fixes of the base images.
                    docker compose build --pull routemaster-salida routemaster-backend routemaster-frontend

                    # Waits until everything answers. If it doesn't, the previous images come back: the
                    # monthly build runs with nobody watching.
                    if ! docker compose up -d --wait --wait-timeout 300 $demo; then
                        docker compose logs --tail=100 $demo || true
                        for service in salida backend frontend; do
                            docker tag "$image-$service:anterior" "$image-$service:latest"
                        done
                        docker compose up -d --wait --wait-timeout 300 $demo
                        echo "The new version didn't start: the previous one is running again."
                        exit 1
                    fi

                    # Old images of this project that nothing uses any more.
                    docker image prune -f --filter label=com.docker.compose.project=routemaster-cicd
                '''
            }
        }
    }

    // -------------------------------------------------------------------------
    // POST ACTIONS
    // -------------------------------------------------------------------------
    // The containers are never removed here: a failed build must not take the website down.
    post {
        success {
            echo 'Pipeline completed successfully! Tests passed and deployment is live.'
        }
        unsuccessful {
            echo 'Pipeline failed or aborted. Container status and backend logs:'
            sh 'docker ps -a --filter name=routemaster- || true'
            sh 'docker logs --tail=200 routemaster-backend || true'
        }
    }
}
