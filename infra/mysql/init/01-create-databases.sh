#!/bin/bash
# Runs ONCE, the first time the MySQL volume is created (docker-entrypoint-initdb.d).
# One MySQL server, but one database and one user per service (ADR 0001): a service can only
# read its own database. Passwords come from infra/.env, never from this file.
# To run it again: docker compose down -v (this deletes all local data).

create_db() {
  local db="$1" user="$2" password="$3"
  if [ -z "$password" ]; then
    echo "Missing password for $user: set it in infra/.env" >&2
    exit 1
  fi
  mysql --protocol=socket -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS \`$db\` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '$user'@'%' IDENTIFIED BY '$password';
GRANT ALL PRIVILEGES ON \`$db\`.* TO '$user'@'%';
SQL
  echo "Created $db for $user"
}

create_db identity_db     identity_user     "$IDENTITY_DB_PASSWORD"
create_db course_db       course_user       "$COURSE_DB_PASSWORD"
create_db content_db      content_user      "$CONTENT_DB_PASSWORD"
create_db enrollment_assessment_db enrollment_user   "$ENROLLMENT_DB_PASSWORD"
create_db review_db       review_user       "$REVIEW_DB_PASSWORD"
create_db notification_db notification_user "$NOTIFICATION_DB_PASSWORD"
mysql --protocol=socket -uroot -p"$MYSQL_ROOT_PASSWORD" -e "FLUSH PRIVILEGES;"
