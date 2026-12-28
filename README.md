\# ITSM - IT Service Management System



A web-based IT Service Management application for managing incidents, service requests, problems, and change requests through a centralized ticketing system.



\## Features



\- JWT-based user authentication.

\- Role-based access control: ADMIN, EMPLOYEE, and USER.

\- Incident, Service Request, Problem, and Change Request management.

\- Automatic unique ticket number generation.

\- Ticket assignment and status management.

\- Priority calculation using Impact and Urgency.

\- Ticket search and filtering.

\- Work notes and resolution details.

\- Administrator user management.



\## Technology Stack



\- \*\*Backend:\*\* Java 17, Spring Boot 3.3.5

\- \*\*API:\*\* Spring Web

\- \*\*Security:\*\* Spring Security, JWT, BCrypt

\- \*\*Persistence:\*\* Spring Data JPA, Hibernate

\- \*\*Database:\*\* H2, MySQL connector

\- \*\*Frontend:\*\* HTML, CSS, JavaScript

\- \*\*Build Tool:\*\* Maven

\- \*\*API Testing:\*\* Postman



\## Project Structure



```text

itsm-app/

â”œâ”€â”€ postman/

â”‚   â””â”€â”€ itsm.json

â”œâ”€â”€ src/

â”‚   â”œâ”€â”€ main/

â”‚   â”‚   â”œâ”€â”€ java/itsm/

â”‚   â”‚   â”‚   â””â”€â”€ App.java

â”‚   â”‚   â””â”€â”€ resources/

â”‚   â”‚       â”œâ”€â”€ application.properties

â”‚   â”‚       â””â”€â”€ static/

â”‚   â”‚           â”œâ”€â”€ app.js

â”‚   â”‚           â”œâ”€â”€ index.html

â”‚   â”‚           â””â”€â”€ style.css

â”‚   â””â”€â”€ test/

â”‚       â””â”€â”€ java/itsm/

â”‚           â””â”€â”€ AppPriorityTest.java

â”œâ”€â”€ pom.xml

â””â”€â”€ README.md

```



The backend entities, repositories, security configuration, and controllers are organized in `App.java`.



\## Requirements



\- JDK 17 or later

\- Maven 3.6.3 or later

\- Internet connection for Maven dependencies



\## Run Locally



\### 1. Clone the repository



```bash

git clone <YOUR\_GITHUB\_REPOSITORY\_URL>

cd itsm-app

```



\### 2. Configure environment variables



\*\*Windows PowerShell:\*\*



```powershell

$env:ADMIN\_PASSWORD="your-strong-admin-password"

$env:JWT\_SECRET="your-32-character-or-longer-secret"

```



\*\*Linux/macOS:\*\*



```bash

export ADMIN\_PASSWORD='your-strong-admin-password'

export JWT\_SECRET='your-32-character-or-longer-secret'

```



\### 3. Start the application



```bash

mvn spring-boot:run

```



\### 4. Open the application



Visit: http://localhost:8080



By default, the application uses an H2 file-based database stored in `./data`.



\## Database Configuration



To use MySQL, configure:



```text

DB\_URL=jdbc:mysql://localhost:3306/itsm?createDatabaseIfNotExist=true

DB\_USER=your\_mysql\_username

DB\_PASSWORD=your\_mysql\_password

```



Ensure MySQL is running and the credentials are valid.



\## API Testing



Import `postman/itsm.json` into Postman.



Run the Login request with the configured credentials. The collection saves the authentication token for subsequent requests.



\## Implementation Notes



\- Ticket numbers use type-specific prefixes: INC, REQ, PRB, and CHG.

\- Ticket statuses include Open, In Progress, Resolved, and Closed.

\- Related Records are maintained as a text field.

\- User accounts can be deactivated instead of permanently deleted.

\- Priority is calculated using an Impact and Urgency matrix and can be manually overridden.

\- The frontend is served by the Spring Boot application.



\## Security Notes



\- Never commit passwords, JWT secrets, or database credentials.

\- Configure sensitive values through environment variables.

\- The local database and generated build files are excluded using `.gitignore`.



\## License



For educational and demonstration purposes.
