# ITSM - IT Service Management System

A web-based IT Service Management (ITSM) application designed to manage and track IT support operations through a centralized service desk.

The application provides four major ticket management modules: Incidents, Service Requests, Problems, and Change Requests. It also includes user authentication, role-based access control, ticket assignment, and administrative user management.

## Features

### Ticket Management
- Create and manage Incidents.
- Handle Service Requests.
- Track and manage Problems.
- Manage Change Requests.
- Generate unique ticket numbers automatically.
- Assign tickets to employees.
- Update ticket status and priority.
- Search and filter tickets.
- Add work notes and resolution details.

### User Management
- JWT-based authentication.
- Role-based access control.
- Three user roles: ADMIN, EMPLOYEE, and USER.
- Admin can create and manage user accounts.
- Admin can change user roles and deactivate accounts.

### Dashboard
- Separate dashboard views based on user access.
- Summary cards for all four ticket categories.
- Recent ticket information.
- Dedicated pages for assigned tickets and personal tickets.

## Technology Stack

| Layer | Technologies |
|---|---|
| Backend | Java 17, Spring Boot 3.3.5 |
| Frontend | HTML, CSS, JavaScript |
| Security | Spring Security, JWT, BCrypt |
| Database | H2, MySQL Connector |
| ORM | Spring Data JPA, Hibernate |
| Build Tool | Apache Maven |
| API Testing | Postman |

## Application Screenshots

### 1. User Registration

![User Registration](screenshots/00-sign-up.png)

### 2. Admin Dashboard

![Admin Dashboard](screenshots/01-admin-dashboard.png)

### 3. Assigned Tickets

![Assigned Tickets](screenshots/02-assigned-tickets.png)

### 4. User Management

![User Management](screenshots/03-user-management.png)

### 5. Employee Dashboard

![Employee Dashboard](screenshots/04-employee-dashboard.png)

### 6. New Incident Form

![New Incident Form](screenshots/05-new-incident-form.png)

### 7. Problem Ticket Details

![Problem Ticket Details](screenshots/06-problem-ticket-details.png)
## Project Structure

```text
ITSM-Service-Desk/
|
|-- postman/
|   |-- itsm.json
|
|-- src/
|   |-- main/
|   |   |-- java/
|   |   |   |-- itsm/
|   |   |       |-- App.java
|   |   |
|   |   |-- resources/
|   |       |-- application.properties
|   |       |-- static/
|   |           |-- index.html
|   |           |-- style.css
|   |           |-- app.js
|   |
|   |-- test/
|       |-- java/
|           |-- itsm/
|               |-- AppPriorityTest.java
|
|-- pom.xml
|-- README.md
|-- .gitignore
```

The backend entities, repositories, security configuration, and controllers are organized within the main application file, `App.java`.

## Requirements

Make sure the following software is installed:

- JDK 17 or later
- Apache Maven 3.6.3 or later
- Git
- Internet connection for downloading Maven dependencies

## Getting Started

### 1. Clone the Repository

```bash
git clone https://github.com/Suchendra-018/ITSM-Service-Desk.git
cd ITSM-Service-Desk
```

### 2. Configure Environment Variables

The application uses environment variables for administrator credentials and JWT security.

**Windows PowerShell**

```powershell
$env:ADMIN_PASSWORD="your-strong-admin-password"
$env:JWT_SECRET="your-secret-key-at-least-32-characters-long"
```

**Linux / macOS**

```bash
export ADMIN_PASSWORD="your-strong-admin-password"
export JWT_SECRET="your-secret-key-at-least-32-characters-long"
```

Use your own secure values. Do not publish actual passwords or secret keys.

### 3. Run the Application

From the project directory, execute:

```bash
mvn spring-boot:run
```

### 4. Access the Application

Open your browser and visit:

http://localhost:8080

The application will start on port 8080.

## Database Configuration

### H2 Database

H2 is configured as the default file-based database.

Database location:

```text
./data/itsm
```

### MySQL Configuration

To use MySQL, configure the following environment variables:

```text
DB_URL=jdbc:mysql://localhost:3306/itsm?createDatabaseIfNotExist=true
DB_USER=your-username
DB_PASSWORD=your-password
```

Make sure the MySQL server is running and the database credentials are correct.

## API Testing with Postman

A Postman collection is included in the repository.

Collection location:

```text
postman/itsm.json
```

Steps:

1. Open Postman.
2. Import the `itsm.json` collection.
3. Configure the login credentials.
4. Execute the Login request.
5. Use the saved authentication token to test protected API endpoints.

## Ticket Information

The application supports four ticket categories:

| Ticket Type | Prefix |
|---|---|
| Incident | INC |
| Service Request | REQ |
| Problem | PRB |
| Change Request | CHG |

Supported ticket statuses:

- Open
- In Progress
- Resolved
- Closed

Priority is calculated using Impact and Urgency and can also be manually overridden.

## Security

- Passwords are stored using BCrypt hashing.
- JWT is used for authentication.
- Role-based authorization protects restricted endpoints.
- Sensitive configuration is supplied through environment variables.
- Local database files and generated build files are excluded through `.gitignore`.


## License

This project is developed for educational and demonstration purposes.