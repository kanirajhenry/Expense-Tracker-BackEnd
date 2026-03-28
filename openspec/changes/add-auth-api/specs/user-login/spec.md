## ADDED Requirements

### Requirement: User can log in with existing credentials

The system SHALL authenticate a registered user by verifying their password against the stored BCrypt hash. On success the system SHALL return a fresh signed JWT.

#### Scenario: Successful login

- **WHEN** `POST /api/auth/login` is called with `{ "username": "kani", "password": "Password1!" }`
- **THEN** the system responds `200 OK`
- **THEN** the response body contains `{ "token": "<jwt>", "username": "kani" }`
- **THEN** the token is a valid HS256 JWT with `sub` set to `"kani"`

#### Scenario: Wrong password rejected

- **WHEN** `POST /api/auth/login` is called with correct username but wrong password
- **THEN** the system responds `401 Unauthorized`
- **THEN** the response body contains `{ "success": false, "message": "Invalid credentials" }`
- **THEN** no token is issued

#### Scenario: Unknown username rejected

- **WHEN** `POST /api/auth/login` is called with a username that does not exist
- **THEN** the system responds `401 Unauthorized`
- **THEN** the error message does NOT distinguish between "user not found" and "wrong password" (prevents username enumeration)

#### Scenario: Blank credentials rejected

- **WHEN** `POST /api/auth/login` is called with `{ "username": "", "password": "" }`
- **THEN** the system responds `400 Bad Request`
- **THEN** field errors are present for both `username` and `password`
