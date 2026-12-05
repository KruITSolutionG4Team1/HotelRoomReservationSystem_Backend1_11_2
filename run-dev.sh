#!/bin/bash

# Load environment variables from .env
set -a
source .env
set +a

# Start Spring Boot application
./mvnw spring-boot:run
