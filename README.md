# Sistema Clínico (`ClinicaDb`)

Proyecto escolar desarrollado para la materia **Administración de Bases de Datos**.  
Es una aplicación de escritorio en Java para la gestión de una clínica médica, enfocada en aplicar operaciones **CRUD**, el patrón **DAO (Data Access Object)**, control de **transacciones** y manejo de permisos directamente desde Java hacia la base de datos.

## ¿Qué se implementa?

- **Operaciones CRUD:** Altas, consultas, actualizaciones y bajas de pacientes, médicos, especialidades, servicios médicos, citas y detalles de atención.
- **Patrón DAO:** Separación de la lógica SQL en la carpeta `src/dao/` usando `PreparedStatement` para mayor seguridad.
- **Transacciones:** Uso de `setAutoCommit(false)`, `commit()` y `rollback()` para asegurar que operaciones críticas se completen correctamente o se reviertan si ocurre un error.
- **Roles y permisos en BD:** Acceso diferenciado según el usuario conectado (`DbaClinica`, `RecepcionClinica` y `MedicoTurno`).
- **Reportes en PDF:** Consulta con filtros y exportación a PDF usando iText 5.

## Tecnologías utilizadas

- **Java:** JDK 26 (interfaz gráfica hecha en Swing puro).
- **Base de datos:** Microsoft SQL Server (2017 o superior).
- **Librerías incluidas en `lib/`:**
  - `mssql-jdbc-13.6.0.jre11.jar` (driver JDBC para SQL Server)
  - `itextpdf-5.5.13.3.jar` (generación de archivos PDF)

## Configuración de la base de datos

Este proyecto está hecho específicamente para **Microsoft SQL Server** y viene configurado por defecto para conectarse a `localhost:1433` en [`src/dao/Conexion.java`](src/dao/Conexion.java).

- **Si usas otra instancia de SQL Server** (por ejemplo `localhost\SQLEXPRESS`), puedes escribirla directamente en el campo **Servidor SQL** al iniciar sesión en la aplicación.
- **Si usas otro motor de base de datos** (como MySQL o PostgreSQL), deberás cambiar el driver JDBC en `lib/`, modificar la URL de conexión en `src/dao/Conexion.java` y adaptar la sintaxis de los scripts SQL y consultas en `src/dao/`.

### Pasos para crear la base de datos

1. Abre **SQL Server Management Studio (SSMS)** con una cuenta administradora (por ejemplo `sa`).
2. Ejecuta el archivo [`scriptClinicav2.sql`](scriptClinicav2.sql).  
   Esto crea la base de datos `ClinicaDb`, las tablas, restricciones, índices, usuarios y permisos.  
   *(Nota: las contraseñas incluidas en el script son solo de ejemplo para pruebas locales; cámbialas si lo usas fuera de un entorno de desarrollo).*
3. *(Opcional)* Si deseas probar el sistema con registros iniciales ficticios, ejecuta también [`datos_prueba.sql`](datos_prueba.sql).

## Cómo ejecutar el proyecto

- **En Apache NetBeans:** Abre la carpeta del proyecto y ejecútalo normalmente (`F6`).
- **En IntelliJ IDEA:**
  1. Abre la carpeta del proyecto con **File > Open**.
  2. Configura el **JDK 26** en **File > Project Structure > Project**.
  3. Verifica que la librería de `lib/` esté agregada en el proyecto.
  4. Ejecuta la clase principal [`src/vista/PrincipalFrame.java`](src/vista/PrincipalFrame.java).

## Estructura principal

```text
Clinica/
├─ src/
│  ├─ modelo/           # Clases/records de datos
│  ├─ dao/              # Conexión y acceso a datos (SQL, CRUD y transacciones)
│  ├─ pdf/              # Generación de reportes PDF
│  └─ vista/            # Ventanas y paneles en Swing
├─ test/                # Pruebas unitarias (JUnit)
├─ lib/                 # Librerías externas (.jar)
├─ scriptClinicav2.sql  # Script limpio de instalación de la base de datos
└─ datos_prueba.sql     # Datos ficticios opcionales para pruebas
```
