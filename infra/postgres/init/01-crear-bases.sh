#!/bin/bash
# Crea una base y un usuario por servicio. Cada usuario solo puede usar su propia base.
# PostgreSQL ejecuta este script UNA sola vez: cuando el volumen de datos está vacío.
set -e

for svc in identity payment; do
  pw_var="$(echo "$svc" | tr '[:lower:]' '[:upper:]')_DB_PASSWORD"   # IDENTITY_DB_PASSWORD, PAYMENT_DB_PASSWORD
  pw="${!pw_var}"
  if [ -z "$pw" ]; then
    echo "Falta la variable $pw_var" >&2
    exit 1
  fi
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<-EOSQL
    CREATE USER ${svc}_user WITH PASSWORD '${pw}';
    CREATE DATABASE ${svc}_db OWNER ${svc}_user;
    REVOKE ALL ON DATABASE ${svc}_db FROM PUBLIC;
EOSQL
  echo "Base ${svc}_db creada para ${svc}_user"
done
