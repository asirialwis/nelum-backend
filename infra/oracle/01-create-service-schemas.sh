#!/usr/bin/env bash
# Runs once, when the Oracle volume is first created. One schema per service, no cross-schema grants:
# a service cannot read another service's tables even though they share a database instance.
set -euo pipefail
for service in IDENTITY CUSTOMER ACCOUNT PAYMENT NOTIFICATION; do
  password_var="${service}_DB_PASSWORD"
  sqlplus -s / as sysdba <<SQL
WHENEVER SQLERROR EXIT FAILURE
ALTER SESSION SET CONTAINER = FREEPDB1;
CREATE USER ${service}_SVC IDENTIFIED BY "${!password_var}"
  DEFAULT TABLESPACE users QUOTA UNLIMITED ON users;
GRANT CREATE SESSION, CREATE TABLE, CREATE SEQUENCE, CREATE TRIGGER TO ${service}_SVC;
EXIT
SQL
  echo "created schema ${service}_SVC"
done
