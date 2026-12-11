#!/bin/sh
# Usage: ./run.sh [port] [data-file]   then open http://localhost:8080
java -cp out clinicconnect.ClinicConnectApp "$@"
