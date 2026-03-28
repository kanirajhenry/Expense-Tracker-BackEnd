# Spring Boot Backend — Universal Patterns

SOLID + Design Patterns + TDD. Use these templates for every module.

---

## TDD Order (follow strictly)

```
1. Write Service interface
2. Write ServiceTest (unit, Mockito) — RED
3. Implement ServiceImpl — GREEN
4. Refactor (Factory, Mapper cleanup) — still GREEN
5. Write ControllerTest (MockMvc integration) — RED
6. Implement Controller — GREEN
7. Write RepositoryTest (@DataJpaTest) for custom queries — RED → GREEN
8. ./mvnw test — full suite green before next module
```

---

## Service Interface (SOLID: I + D)

Define the contract before any implementation. Split read/write if consumers differ.

```java
// Segregated interfaces (Interface Segregation Principle)
public interface BudgetReader {
    List<BudgetResponse> findAll(String username);
    BudgetResponse findById(UUID id, String username);
}

public interface BudgetWriter {
    BudgetResponse create(BudgetRequest request, String username);
    BudgetResponse update(UUID id, BudgetRequest request, String username);
    void delete(UUID id, String username);
}

// Combined for controllers; SummaryService only depends on BudgetReader
public interface BudgetService extends BudgetReader, BudgetWriter {}
```

---

## Unit Test — Service (write FIRST, before ServiceImpl)

```java
@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    @Mock BudgetRepository budgetRepository;
    @Mock UserRepository userRepository;
    @Mock BudgetFactory budgetFactory;

    @InjectMocks BudgetServiceImpl budgetService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(UUID.randomUUID())
                .username("testuser")
                .build();
    }

    @Test
    void findAll_withTwoBudgets_returnsOnlyUserBudgets() {
        // Arrange
        var b1 = Budget.builder().id(UUID.randomUUID()).name("Groceries")
                .limitAmount(new BigDecimal("500")).user(testUser).expenses(List.of()).build();
        var b2 = Budget.builder().id(UUID.randomUUID()).name("Transport")
                .limitAmount(new BigDecimal("200")).user(testUser).expenses(List.of()).build();
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(budgetRepository.findByUserAndDeletedAtIsNull(testUser)).thenReturn(List.of(b1, b2));

        // Act
        List<BudgetResponse> result = budgetService.findAll("testuser");

        // Assert
        assertThat(result).hasSize(2);
        assertThat(result).extracting(BudgetResponse::getName)
                .containsExactly("Groceries", "Transport");
    }

    @Test
    void create_withValidRequest_returnsBudgetWithZeroSpent() {
        // Arrange
        var request = BudgetRequest.builder().name("Groceries").limit(new BigDecimal("500")).build();
        var budget = Budget.builder().id(UUID.randomUUID()).name("Groceries")
                .limitAmount(new BigDecimal("500")).user(testUser).expenses(List.of()).build();
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(budgetFactory.create(request, testUser)).thenReturn(budget);
        when(budgetRepository.save(budget)).thenReturn(budget);

        // Act
        BudgetResponse result = budgetService.create(request, "testuser");

        // Assert
        assertThat(result.getName()).isEqualTo("Groceries");
        assertThat(result.getSpent()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getRemaining()).isEqualByComparingTo(new BigDecimal("500"));
    }

    @Test
    void delete_whenCallerIsNotOwner_throwsAccessDeniedException() {
        // Arrange
        var otherUser = User.builder().username("otheruser").build();
        var budget = Budget.builder().id(UUID.randomUUID()).user(otherUser).build();
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(budgetRepository.findById(budget.getId())).thenReturn(Optional.of(budget));

        // Act & Assert
        assertThatThrownBy(() -> budgetService.delete(budget.getId(), "testuser"))
                .isInstanceOf(AccessDeniedException.class);
        verify(budgetRepository, never()).save(any());
    }

    @Test
    void findById_whenBudgetNotFound_throwsResourceNotFoundException() {
        // Arrange
        var missingId = UUID.randomUUID();
        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(budgetRepository.findById(missingId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> budgetService.findById(missingId, "testuser"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(missingId.toString());
    }
}
```

---

## Service Implementation (write AFTER tests are red)

```java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BudgetServiceImpl implements BudgetService {

    // Dependency Inversion — depend on interfaces, not concrete classes
    private final BudgetRepository budgetRepository;
    private final UserRepository userRepository;
    private final BudgetFactory budgetFactory;   // Factory pattern

    @Override
    public List<BudgetResponse> findAll(String username) {
        User user = resolveUser(username);
        return budgetRepository.findByUserAndDeletedAtIsNull(user)
                .stream()
                .map(BudgetMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public BudgetResponse create(BudgetRequest request, String username) {
        User user = resolveUser(username);
        Budget budget = budgetFactory.create(request, user);  // Factory pattern
        return BudgetMapper.toResponse(budgetRepository.save(budget));
    }

    @Override
    public BudgetResponse findById(UUID id, String username) {
        User user = resolveUser(username);
        Budget budget = findAndVerifyOwnership(id, user);
        return BudgetMapper.toResponse(budget);
    }

    @Override
    @Transactional
    public BudgetResponse update(UUID id, BudgetRequest request, String username) {
        User user = resolveUser(username);
        Budget budget = findAndVerifyOwnership(id, user);
        budget.setName(request.getName());
        budget.setLimitAmount(request.getLimit());
        return BudgetMapper.toResponse(budgetRepository.save(budget));
    }

    @Override
    @Transactional
    public void delete(UUID id, String username) {
        User user = resolveUser(username);
        Budget budget = findAndVerifyOwnership(id, user);
        budget.setDeletedAt(LocalDateTime.now());
        budgetRepository.save(budget);
    }

    // Single Responsibility — private helpers keep public methods clean
    private User resolveUser(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    private Budget findAndVerifyOwnership(UUID id, User user) {
        Budget budget = budgetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found: " + id));
        if (!budget.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Not your resource");
        }
        return budget;
    }
}
```

---

## Factory Pattern (Single Responsibility — entity construction)

```java
@Component
public class BudgetFactory {

    public Budget create(BudgetRequest request, User owner) {
        return Budget.builder()
                .name(request.getName())
                .limitAmount(request.getLimit())
                .user(owner)
                .expenses(new ArrayList<>())
                .build();
    }
}

// Factory test — pure unit test, no Spring context needed
class BudgetFactoryTest {

    private final BudgetFactory factory = new BudgetFactory();

    @Test
    void create_setsAllFieldsFromRequest() {
        var request = BudgetRequest.builder().name("Groceries").limit(new BigDecimal("500")).build();
        var user = User.builder().id(UUID.randomUUID()).build();

        Budget result = factory.create(request, user);

        assertThat(result.getName()).isEqualTo("Groceries");
        assertThat(result.getLimitAmount()).isEqualByComparingTo(new BigDecimal("500"));
        assertThat(result.getUser()).isEqualTo(user);
        assertThat(result.getDeletedAt()).isNull();
    }
}
```

---

## Controller Integration Test (write BEFORE controller)

```java
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BudgetControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired BudgetRepository budgetRepository;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        // Create test user and obtain JWT
        token = registerAndLogin("testuser", "Password1!");
    }

    @Test
    void createBudget_withValidRequest_returns201AndBudget() throws Exception {
        var request = new BudgetRequest("Groceries", new BigDecimal("500.00"));

        mockMvc.perform(post("/api/budgets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Groceries"))
                .andExpect(jsonPath("$.data.limit").value(500.00))
                .andExpect(jsonPath("$.data.spent").value(0))
                .andExpect(jsonPath("$.data.remaining").value(500.00));
    }

    @Test
    void createBudget_withoutToken_returns401() throws Exception {
        var request = new BudgetRequest("Groceries", new BigDecimal("500.00"));

        mockMvc.perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createBudget_withBlankName_returns400WithFieldError() throws Exception {
        var request = new BudgetRequest("", new BigDecimal("500.00"));

        mockMvc.perform(post("/api/budgets")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[?(@.field=='name')]").exists());
    }

    @Test
    void getBudget_whenOwnedByOtherUser_returns403() throws Exception {
        String otherToken = registerAndLogin("other", "Password1!");
        // Create budget as other user, try to access as testuser
        // ...
        mockMvc.perform(get("/api/budgets/{id}", someBudgetId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}
```

---

## REST Controller (Single Responsibility — HTTP only)

```java
@RestController
@RequestMapping("/api/budgets")
@RequiredArgsConstructor
@Tag(name = "Budget")
public class BudgetController {

    // Depend on interface, not implementation (Dependency Inversion)
    private final BudgetService budgetService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<BudgetResponse>>> getAll(
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(ApiResponse.success(budgetService.findAll(user.getUsername())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BudgetResponse>> create(
            @Valid @RequestBody BudgetRequest request,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(budgetService.create(request, user.getUsername())));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BudgetResponse>> getById(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(ApiResponse.success(budgetService.findById(id, user.getUsername())));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BudgetResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody BudgetRequest request,
            @AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(ApiResponse.success(budgetService.update(id, request, user.getUsername())));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails user) {
        budgetService.delete(id, user.getUsername());
        return ResponseEntity.noContent().build();
    }
}
```

---

## Repository Interface

```java
@Repository
public interface BudgetRepository extends JpaRepository<Budget, UUID> {

    List<Budget> findByUserAndDeletedAtIsNull(User user);

    @Query("SELECT b FROM Budget b LEFT JOIN FETCH b.expenses " +
           "WHERE b.id = :id AND b.deletedAt IS NULL")
    Optional<Budget> findByIdWithExpenses(@Param("id") UUID id);
}

// Repository test — @DataJpaTest, custom queries only
@DataJpaTest
class BudgetRepositoryTest {

    @Autowired BudgetRepository budgetRepository;
    @Autowired TestEntityManager em;

    @Test
    void findByUserAndDeletedAtIsNull_excludesSoftDeleted() {
        var user = em.persist(User.builder().username("u").password("p").build());
        var active = em.persist(Budget.builder().name("Active").limitAmount(BigDecimal.TEN).user(user).build());
        var deleted = em.persist(Budget.builder().name("Deleted").limitAmount(BigDecimal.TEN)
                .user(user).deletedAt(LocalDateTime.now()).build());
        em.flush();

        List<Budget> result = budgetRepository.findByUserAndDeletedAtIsNull(user);

        assertThat(result).containsOnly(active);
        assertThat(result).doesNotContain(deleted);
    }
}
```

---

## Strategy Pattern — Alert Levels

```java
// Open/Closed: add new strategy without modifying existing code
public interface AlertStrategy {
    boolean applies(BigDecimal percentUsed);
    AlertLevel level();
}

@Component
public class WarningAlertStrategy implements AlertStrategy {
    @Override public boolean applies(BigDecimal percentUsed) {
        return percentUsed.compareTo(new BigDecimal("80")) >= 0
            && percentUsed.compareTo(new BigDecimal("100")) < 0;
    }
    @Override public AlertLevel level() { return AlertLevel.WARNING; }
}

@Component
public class CriticalAlertStrategy implements AlertStrategy {
    @Override public boolean applies(BigDecimal percentUsed) {
        return percentUsed.compareTo(new BigDecimal("100")) >= 0;
    }
    @Override public AlertLevel level() { return AlertLevel.CRITICAL; }
}

// Strategy test
class AlertStrategyTest {

    @Test
    void warningStrategy_at80Percent_applies() {
        var strategy = new WarningAlertStrategy();
        assertThat(strategy.applies(new BigDecimal("80"))).isTrue();
        assertThat(strategy.applies(new BigDecimal("79.99"))).isFalse();
        assertThat(strategy.applies(new BigDecimal("100"))).isFalse(); // critical owns 100%
    }

    @Test
    void criticalStrategy_at100Percent_applies() {
        var strategy = new CriticalAlertStrategy();
        assertThat(strategy.applies(new BigDecimal("100"))).isTrue();
        assertThat(strategy.applies(new BigDecimal("150"))).isTrue();
        assertThat(strategy.applies(new BigDecimal("99.99"))).isFalse();
    }
}
```

---

## JPA Entity

```java
@Entity
@Table(name = "budgets")
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Budget extends BaseEntity {

    @Column(nullable = false)
    private String name;

    @Column(name = "limit_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal limitAmount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToMany(mappedBy = "budget", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Expense> expenses = new ArrayList<>();
}
```

---

## Base Entity

```java
@MappedSuperclass
@Getter @Setter
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;

    @PrePersist
    protected void onCreate() { createdAt = updatedAt = LocalDateTime.now(); }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }
}
```

---

## DTO Pattern

```java
// Request — validated at entry boundary
@Data @NoArgsConstructor @AllArgsConstructor @Builder
public class BudgetRequest {
    @NotBlank(message = "Name is required")
    @Size(max = 100)
    private String name;

    @NotNull(message = "Limit is required")
    @Positive(message = "Limit must be positive")
    private BigDecimal limit;
}

// Response — immutable
@Value @Builder
public class BudgetResponse {
    UUID id;
    String name;
    BigDecimal limit;
    BigDecimal spent;
    BigDecimal remaining;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}
```

---

## Mapper (Single Responsibility — DTO transformation only)

```java
public final class BudgetMapper {

    private BudgetMapper() {}

    public static BudgetResponse toResponse(Budget budget) {
        BigDecimal spent = budget.getExpenses().stream()
                .filter(e -> e.getDeletedAt() == null)
                .map(Expense::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return BudgetResponse.builder()
                .id(budget.getId())
                .name(budget.getName())
                .limit(budget.getLimitAmount())
                .spent(spent)
                .remaining(budget.getLimitAmount().subtract(spent))
                .createdAt(budget.getCreatedAt())
                .updatedAt(budget.getUpdatedAt())
                .build();
    }
}
```

---

## Global Exception Handler

```java
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex, HttpServletRequest req) {
        return problem(HttpStatus.NOT_FOUND, ex.getMessage(), req);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> new FieldError(f.getField(), f.getDefaultMessage()))
                .toList();
        return ResponseEntity.badRequest().body(ErrorResponse.withErrors(400, "Validation failed", req.getRequestURI(), errors));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleForbidden(AccessDeniedException ex, HttpServletRequest req) {
        return problem(HttpStatus.FORBIDDEN, "Access denied", req);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleAll(Exception ex, HttpServletRequest req) {
        log.error("Unhandled exception", ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", req);
    }

    private ResponseEntity<ErrorResponse> problem(HttpStatus status, String message, HttpServletRequest req) {
        return ResponseEntity.status(status).body(ErrorResponse.of(status.value(), message, req.getRequestURI()));
    }
}
```

---

## ApiResponse Wrapper

```java
@Value @Builder
public class ApiResponse<T> {
    boolean success;
    String message;
    T data;

    public static <T> ApiResponse<T> success(T data) {
        return ApiResponse.<T>builder().success(true).message("OK").data(data).build();
    }
}
```

---

## JWT Token Provider

```java
@Component
public class JwtTokenProvider {

    @Value("${jwt.secret}") private String secret;
    @Value("${jwt.expiration}") private long expiration;

    private SecretKey key() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }

    public String generateToken(String username) {
        return Jwts.builder().subject(username)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expiration))
                .signWith(key()).compact();
    }

    public String extractUsername(String token) {
        return claims(token).getSubject();
    }

    public boolean isTokenValid(String token, UserDetails userDetails) {
        try {
            return extractUsername(token).equals(userDetails.getUsername()) && !isExpired(token);
        } catch (JwtException e) { return false; }
    }

    private Claims claims(String token) {
        return Jwts.parser().verifyWith(key()).build().parseSignedClaims(token).getPayload();
    }

    private boolean isExpired(String token) {
        return claims(token).getExpiration().before(new Date());
    }
}

// JWT test
class JwtTokenProviderTest {

    @Test
    void generateAndValidate_roundTrip_success() {
        // Arrange — inject via @Value simulation
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "secret", Base64.getEncoder().encodeToString(new byte[32]));
        ReflectionTestUtils.setField(provider, "expiration", 86400000L);

        UserDetails user = new org.springframework.security.core.userdetails.User(
                "testuser", "pass", List.of());

        // Act
        String token = provider.generateToken("testuser");

        // Assert
        assertThat(provider.isTokenValid(token, user)).isTrue();
        assertThat(provider.extractUsername(token)).isEqualTo("testuser");
    }

    @Test
    void isTokenValid_withExpiredToken_returnsFalse() {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "secret", Base64.getEncoder().encodeToString(new byte[32]));
        ReflectionTestUtils.setField(provider, "expiration", -1000L); // already expired

        UserDetails user = new org.springframework.security.core.userdetails.User("u", "p", List.of());
        String token = provider.generateToken("u");

        assertThat(provider.isTokenValid(token, user)).isFalse();
    }
}
```

---

## Security Config

```java
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final UserDetailsService userDetailsService;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/**", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        var provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
```

---

## Architecture Principles (summary)

1. **Write tests first** — failing test drives every class into existence
2. **Interface before implementation** — define contract, then implement (D)
3. **One reason to change** — controller = HTTP, service = rules, factory = construction, mapper = transform (S)
4. **Extend, don't modify** — new strategy/calculator, not edited if-else chains (O)
5. **Inject interfaces** — `BudgetService`, not `BudgetServiceImpl` in constructor (D)
6. **Ownership checked in service** — never in controller; throws `AccessDeniedException` (S)
7. **Entities stop at service boundary** — mappers convert before returning (S)
8. **Test naming** — `method_state_expectation` always; no vague `testCreate()`
