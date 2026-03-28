## 1. Common Foundation

- [x] 1.1 Create `common/BaseEntity.java` — UUID id, createdAt, updatedAt, deletedAt with `@PrePersist` / `@PreUpdate`
- [x] 1.2 Create `common/ApiResponse.java` — generic `{ success, message, data }` envelope with `ApiResponse.success(data)` factory
- [x] 1.3 Create `common/ErrorResponse.java` — `{ status, message, path, timestamp, errors }` for error payloads
- [x] 1.4 Create `common/ResourceNotFoundException.java` — extends `RuntimeException`
- [x] 1.5 Create `common/GlobalExceptionHandler.java` — `@RestControllerAdvice` handling ResourceNotFoundException, MethodArgumentNotValidException, AccessDeniedException, Exception

## 2. JWT — Test First

- [x] 2.1 Write `auth/JwtTokenProviderTest.java` — test `generateToken`, `extractUsername`, `isTokenValid` (valid + expired + tampered) using `ReflectionTestUtils` — **run: RED**
- [x] 2.2 Implement `auth/JwtTokenProvider.java` — `generateToken`, `extractUsername`, `isTokenValid`, `isExpired` using jjwt 0.12.3 — **run: GREEN**

## 3. User Entity & Repository — Test First

- [x] 3.1 Write `auth/UserRepositoryTest.java` (`@DataJpaTest`) — test `findByUsername` found/not-found, `existsByUsername` true/false — **run: RED**
- [x] 3.2 Create `auth/User.java` — `@Entity`, extends `BaseEntity`, `username` (unique), `password` fields, implements `UserDetails`
- [x] 3.3 Create `auth/UserRepository.java` — `JpaRepository<User, UUID>`, add `findByUsername` and `existsByUsername` — **run: GREEN**

## 4. Auth Service — Test First

- [x] 4.1 Define `auth/AuthService.java` interface — `AuthResponse register(AuthRequest)` and `AuthResponse login(AuthRequest)`
- [x] 4.2 Create `auth/dto/AuthRequest.java` — `@NotBlank username`, `@NotBlank @Size(min=8) password`
- [x] 4.3 Create `auth/dto/AuthResponse.java` — `token`, `username`
- [x] 4.4 Write `auth/AuthServiceTest.java` (unit, Mockito) — test all scenarios: successful register, duplicate username → UsernameAlreadyTakenException, successful login, wrong password → BadCredentialsException — **run: RED**
- [x] 4.5 Create `auth/UsernameAlreadyTakenException.java` — extends `RuntimeException`
- [x] 4.6 Implement `auth/AuthServiceImpl.java` — register (check duplicate, BCrypt hash, save, issue JWT), login (load user, verify password, issue JWT) — **run: GREEN**
- [x] 4.7 Add `UsernameAlreadyTakenException` → 409 handler to `GlobalExceptionHandler`

## 5. UserDetailsService

- [x] 5.1 Implement `auth/UserDetailsServiceImpl.java` — `@Service` implementing `UserDetailsService`; loads `User` by username, throws `UsernameNotFoundException` if missing

## 6. Security Config & JWT Filter

- [x] 6.1 Implement `auth/JwtAuthFilter.java` — `OncePerRequestFilter`; extract Bearer token, call `JwtTokenProvider.isTokenValid`, set `SecurityContextHolder`
- [x] 6.2 Implement `auth/SecurityConfig.java` — `@Configuration @EnableWebSecurity`; STATELESS session, permit `/api/auth/**` + `/swagger-ui/**` + `/v3/api-docs/**`, add `JwtAuthFilter` before `UsernamePasswordAuthenticationFilter`, wire `authenticationProvider`, `passwordEncoder` (BCrypt 12), `authenticationManager` beans

## 7. Auth Controller — Test First

- [x] 7.1 Write `auth/AuthControllerTest.java` (`@SpringBootTest`, `@AutoConfigureMockMvc`, `@Transactional`) — test all spec scenarios: register success → 201 + token, register duplicate → 409, register blank fields → 400 with field errors, login success → 200 + token, login wrong password → 401, login blank → 400, protected route without token → 401, protected route with valid token → not 401 — **run: RED**
- [x] 7.2 Implement `auth/AuthController.java` — `POST /api/auth/register` and `POST /api/auth/login`; thin controller delegating to `AuthService` — **run: GREEN**

## 8. Configuration

- [x] 8.1 Add to `application.properties`: `jwt.secret` (base64 256-bit placeholder + comment to override in prod), `jwt.expiration=86400000`
- [x] 8.2 Add `spring.datasource.*` and `spring.jpa.hibernate.ddl-auto=update` properties if not already present

## 9. Verification

- [x] 9.1 Run `./mvnw test` — all tests green (JwtTokenProviderTest, UserRepositoryTest, AuthServiceTest, AuthControllerTest)
- [x] 9.2 Smoke test: `POST /api/auth/register` → copy token → `GET /api/budgets` with Bearer token → 200 (empty array once Budget module exists, not 401)
- [x] 9.3 Confirm `/api/budgets` without token returns 401
