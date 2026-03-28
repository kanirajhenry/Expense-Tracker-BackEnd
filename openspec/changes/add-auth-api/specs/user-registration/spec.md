## ADDED Requirements

### Requirement: User can register a new account

The system SHALL allow a new user to register with a unique username and password. On success the system SHALL return a signed JWT that the client can use immediately.

#### Scenario: Successful registration

- **WHEN** `POST /api/auth/register` is called with `{ "username": "kani", "password": "Password1!" }`
- **THEN** the system responds `201 Created`
- **THEN** the response body contains `{ "token": "<jwt>", "username": "kani" }`
- **THEN** the token is a valid HS256 JWT signed with the configured secret
- **THEN** a `User` record is persisted with BCrypt-hashed password (not plaintext)

#### Scenario: Duplicate username rejected

- **WHEN** `POST /api/auth/register` is called with a username that already exists
- **THEN** the system responds `409 Conflict`
- **THEN** the response body contains `{ "success": false, "message": "Username already taken" }`
- **THEN** no new `User` record is created

#### Scenario: Blank username rejected

- **WHEN** `POST /api/auth/register` is called with `{ "username": "", "password": "Password1!" }`
- **THEN** the system responds `400 Bad Request`
- **THEN** the response body contains a field error for `username`

#### Scenario: Short password rejected

- **WHEN** `POST /api/auth/register` is called with a password shorter than 8 characters
- **THEN** the system responds `400 Bad Request`
- **THEN** the response body contains a field error for `password`

#### Scenario: Missing request body fields

- **WHEN** `POST /api/auth/register` is called with `{}`
- **THEN** the system responds `400 Bad Request`
- **THEN** field errors are present for both `username` and `password`
