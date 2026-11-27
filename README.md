# byMED Logística — Backend API

API REST em **Java 21** + **Spring Boot 3.5.16** + **PostgreSQL/Supabase** + **Flyway** + **Spring Security**.

## Configuração Rápida
1. Copie `backend/.env.example` para `backend/.env` e preencha `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`.
2. Suba a API: `cd backend && ./mvnw spring-boot:run`
3. Acesse o Swagger UI: `http://localhost:8080/swagger-ui/index.html` (use `POST /api/v1/auth/login` primeiro).
4. Rode os testes: `cd backend && ./mvnw clean test`
