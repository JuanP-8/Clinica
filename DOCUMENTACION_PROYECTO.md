# Documentación Técnica General — Sistema Clínico (`ClinicaDb`)

Documentación integral del proyecto **`ClinicaDb`**: arquitectura, base de datos, flujos de ejecución, reglas de negocio y referencia completa de **las 38 clases Java** repartidas en los paquetes `modelo`, `dao`, `pdf` y `vista`, detallando cada constructor, constante, atributo relevante y método.

---

## Tabla de contenidos

1. [Visión general, entorno y configuración](#1-visión-general-entorno-y-configuración)
2. [Arquitectura, base de datos y flujos del sistema](#2-arquitectura-base-de-datos-y-flujos-del-sistema)
3. [Capa `modelo` — Records de datos (8 clases)](#3-capa-modelo--records-de-datos-8-clases)
4. [Capa `dao` — Acceso a datos y conexión (10 clases)](#4-capa-dao--acceso-a-datos-y-conexión-10-clases)
5. [Capa `pdf` — Generación de reportes PDF (1 clase)](#5-capa-pdf--generación-de-reportes-pdf-1-clase)
6. [Capa `vista` — Interfaz gráfica Swing (19 clases)](#6-capa-vista--interfaz-gráfica-swing-19-clases)
7. [Reglas de negocio consolidadas y glosario técnico](#7-reglas-de-negocio-consolidadas-y-glosario-técnico)

---

## 1. Visión general, entorno y configuración

**`ClinicaDb`** es una aplicación de escritorio para la administración de una clínica médica. Permite autenticar usuarios directamente contra **SQL Server**, controlar los módulos visibles según el rol conectado, registrar entidades clínicas, consultar reportes con filtros, exportar reportes a **PDF**, editar registros en diálogos modales y eliminar información respetando integridad referencial y reglas operativas.

### Stack tecnológico y librerías

| Elemento | Detalle |
|---|---|
| Lenguaje y compilación | **Java 26** (`javac.source=26`, `javac.target=26`, codificación `UTF-8`) |
| Interfaz gráfica | **Swing puro** (`javax.swing` / `java.awt`), sin diseñadores `.form` |
| Persistencia | **JDBC estándar** con `PreparedStatement` parametrizado |
| Base de datos | **Microsoft SQL Server** (instancia por defecto `localhost\SQL25`, base `ClinicaDb`) |
| Driver JDBC | `lib/mssql-jdbc-13.6.0.jre11.jar` |
| Generación PDF | **iText 5** (`lib/itextpdf-5.5.13.3.jar`) |
| Entorno / empaquetado | Proyecto Ant de **Apache NetBeans** (`build.xml`, `nbproject/project.properties`) |
| Punto de entrada | `vista.PrincipalFrame` (`main.class=vista.PrincipalFrame`) |
| Artefacto distribuible | `dist/Clinica.jar` (con copias de librerías en `dist/lib/`) |

### Estructura del proyecto

```text
Clinica/
├─ src/
│  ├─ modelo/     (8 records inmutables de transferencia de datos)
│  ├─ dao/        (10 clases: gestión de conexión + acceso SQL por entidad/módulo)
│  ├─ pdf/        (1 clase: generador de reportes PDF con iText 5)
│  └─ vista/      (19 clases Swing: login, ventana principal, altas, reportes, CRUD)
├─ lib/
│  ├─ mssql-jdbc-13.6.0.jre11.jar
│  └─ itextpdf-5.5.13.3.jar
├─ nbproject/     (configuración de compilación y classpath en project.properties)
├─ build/         (clases .class compiladas)
├─ dist/          (Clinica.jar listo para distribución)
├─ build.xml      (script Ant de compilación)
└─ manifest.mf    (manifiesto del JAR)
```

---

## 2. Arquitectura, base de datos y flujos del sistema

### 2.1 Arquitectura en capas

El código aplica una separación estricta por responsabilidades: las vistas **nunca** ejecutan SQL directamente; delegan en los DAO, intercambian datos inmutables mediante los `record` de `modelo` y generan archivos mediante `ReportePDF`.

```mermaid
flowchart LR
    Usuario["Usuario (Swing UI)"] --> Vista["vista (19 clases)"]
    Vista --> DAO["dao (10 clases)"]
    Vista --> PDF["pdf (ReportePDF)"]
    Vista --> Modelo["modelo (8 records)"]
    DAO --> Modelo
    PDF --> Modelo
    DAO --> Conexion["dao.Conexion (DriverManager)"]
    Conexion --> SQL["SQL Server (ClinicaDb)"]
    PDF --> Disco["Archivo .pdf (Downloads)"]
```

### 2.2 Modelo relacional reflejado en el código SQL

Las consultas de `src/dao/` operan sobre **6 tablas** en `ClinicaDb`:

```mermaid
erDiagram
    Especialidades ||--o{ Medicos : "IdEspecialidad"
    Pacientes ||--o{ Citas : "IdPaciente"
    Medicos ||--o{ Citas : "IdMedico"
    Citas ||--o{ DetallesAtencion : "IdCita (ON DELETE CASCADE)"
    ServiciosMedicos ||--o{ DetallesAtencion : "IdServicio"

    Especialidades {
        int IdEspecialidad PK
        varchar NombreEspecialidad "max 100"
    }
    Medicos {
        int IdMedico PK
        varchar NombreCompleto "max 100"
        varchar CedulaProfesional "max 20, alfanumerica"
        int IdEspecialidad FK
    }
    Pacientes {
        int IdPaciente PK
        varchar Nombre "max 50"
        varchar Apellidos "max 50"
        date FechaNacimiento "1900-01-01 a hoy"
        varchar Telefono "max 15, digitos y guiones"
        varchar Email "max 100, opcional NULL"
    }
    ServiciosMedicos {
        int IdServicio PK
        varchar Descripcion "max 100"
        decimal CostoBase "DECIMAL(10,2) > 0"
    }
    Citas {
        int IdCita PK
        date Fecha
        time Hora "HH:mm"
        varchar Estado "7 valores CHECK"
        varchar Motivo "max 200"
        int IdPaciente FK
        int IdMedico FK
    }
    DetallesAtencion {
        int IdDetalle PK
        decimal Subtotal "DECIMAL(10,2) > 0"
        int IdCita FK
        int IdServicio FK
    }
```

> **Integridad referencial y cascada:** únicamente `DetallesAtencion -> Citas` utiliza `ON DELETE CASCADE` (por ello `EliminacionesPanel` muestra una advertencia de cascada al borrar una cita `Programada`). Todas las demás llaves foráneas bloquean el borrado del padre generando el código de error SQL `547`.

### 2.3 Roles y matriz de acceso

La seguridad funciona en **dos niveles**: la interfaz en `PrincipalFrame` oculta módulos/pestañas según el usuario conectado, y SQL Server valida permisos reales (traduciendo errores `229` y `230` en los paneles).

| Módulo / Pestaña | `DbaClinica` (Administrador) | `RecepcionClinica` (Recepción) | `MedicoTurno` (Médico en turno) |
|---|:-:|:-:|:-:|
| Pacientes (alta) | ✔ | ✔ | — |
| Especialidades (alta) | ✔ | — | — |
| Servicios Médicos (alta) | ✔ | — | — |
| Médicos (alta) | ✔ | — | — |
| Citas (alta) | ✔ | ✔ | — |
| Detalles Atención (alta) | ✔ | — | ✔ |
| Reportes (Agenda, Atenciones, Pacientes) | ✔ (3 pestañas) | ✔ (3 pestañas) | — |
| Actualizaciones | ✔ (6 pestañas) | ✔ (Pacientes y Citas) | — |
| Eliminaciones | ✔ (6 pestañas) | ✔ (Pacientes y Citas) | — |

Si un usuario SQL válido no corresponde a ninguno de los tres roles anteriores, `PrincipalFrame` detecta `botonesMenu.isEmpty()`, avisa `"Acceso Restringido"` y cierra la aplicación (`System.exit(0)`).

### 2.4 Flujo de arranque, autenticación y sesión

```mermaid
sequenceDiagram
    participant M as PrincipalFrame.main
    participant L as LoginDialog
    participant C as Conexion
    participant S as SQL Server
    participant F as PrincipalFrame

    M->>L: iniciarAplicacion() -> new LoginDialog().mostrar()
    L->>L: Valida servidor (PATRON_SERVIDOR) y usuario
    L->>C: probarConexion(servidor, usuario, password)
    C->>S: DriverManager.getConnection(...) + test.isValid(5)
    S-->>C: Conexión válida
    C-->>L: OK (sin haber mutado estado aún)
    L->>C: configurarServidor(...) + configurarCredenciales(...)
    L-->>M: true
    M->>F: new PrincipalFrame().setVisible(true)
    F->>F: cargarModulosPermitidos() -> muestra primer módulo
```

### 2.5 Flujo de recarga automática y consultas asíncronas

- **Navegación sin múltiples ventanas:** `PrincipalFrame` usa `CardLayout` para alternar paneles dentro de `contenedorCentral`. Al mostrar un panel, Swing dispara `ComponentEvent.componentShown`:
  - En formularios (`FormularioPanel`), llama a `alMostrar()` para recargar combos (`MedicoPanel`, `CitaPanel`, `DetalleAtencionPanel`).
  - En módulos con pestañas (`ReportesPanel`, `ActualizacionesPanel`, `EliminacionesPanel`), tanto `componentShown` como `pestanas.addChangeListener(...)` llaman a `refrescarPestanaActual()` → `alMostrar()`.
- **Hilos de ejecución:**
  - `ReporteBasePanel.buscar()` corre sus consultas SQL en segundo plano mediante `SwingWorker`, cancelando cualquier consulta previa en curso y controlando el orden de respuesta con `secuenciaBusqueda`.
  - Las altas, actualizaciones, eliminaciones, recarga de combos y pruebas de conexión se ejecutan síncronamente en el Event Dispatch Thread (EDT).

### 2.6 Patrón transaccional JDBC

Todas las operaciones de **escritura** (`INSERT`, `UPDATE`, `DELETE`) en los DAO aplican el mismo esquema transaccional explícito:

1. Abrir conexión con `try (Connection con = Conexion.obtener())`.
2. Desactivar auto-commit: `con.setAutoCommit(false)`.
3. Ejecutar `PreparedStatement` (y lectura de llaves generadas con `Statement.RETURN_GENERATED_KEYS` en inserciones, o verificación previa de estado en `DetalleAtencionDAO.insertar`).
4. Confirmar con `con.commit()`.
5. Ante cualquier `SQLException`, ejecutar `con.rollback()` y relanzar `ex` para que la vista traduzca el código de error.
6. En `finally`, restaurar `con.setAutoCommit(true)`.

Todas las operaciones de **lectura** (`SELECT`) utilizan `try-with-resources` cerrando `Connection`, `PreparedStatement` y `ResultSet` sin abrir transacciones manuales.

### 2.7 Traducción de códigos de error de SQL Server

| Código SQL | Significado en SQL Server | Dónde se traduce | Mensaje al usuario |
|---|---|---|---|
| `2627`, `2601` | Violación de llave primaria o índice `UNIQUE` (dato duplicado) | `FormularioPanel`, `ActualizacionBasePanel` | Ya existe un registro con ese valor duplicado |
| `547` | Violación de restricción `CHECK` o integridad referencial (`FOREIGN KEY`) | `FormularioPanel`, `ActualizacionBasePanel`, `EliminacionBasePanel` | Regla de validación o registros relacionados impiden la operación |
| `229`, `230` | Permiso denegado sobre tabla/objeto (`229`) o columna (`230`) | `FormularioPanel`, `ReporteBasePanel`, `ActualizacionBasePanel`, `EliminacionBasePanel` | Sin permisos suficientes con el usuario SQL actual |
| Otros | Error de red, timeout o SQL genérico | Todos los paneles base | `"Error de base de datos: " + ex.getMessage()` |

---

## 3. Capa `modelo` — Records de datos (8 clases)

Todos los tipos de `src/modelo/` son **`record` de Java**, lo que proporciona inmutabilidad, constructor canónico, métodos accesores con el nombre exacto de cada campo (`p.nombre()`, `c.fecha()`, etc.), `equals`, `hashCode` y `toString` automáticos.

### 3.1 `modelo.Paciente` (`src/modelo/Paciente.java`)
Representa los datos de un paciente para altas y ediciones.
- **Componentes:** `String nombre`, `String apellidos`, `LocalDate fechaNacimiento`, `String telefono`, `String email`.
- **Detalles clave:** usa `LocalDate` para garantizar fechas reales del calendario y `String` en `telefono` para permitir guiones (`618-555-0200`). `email` puede llegar vacío o `null` (los DAO convierten cadenas en blanco a `NULL` real en SQL).
- **Usado en:** `PacienteDAO`, `ActualizacionDAO`, `PacientePanel`, `ActualizacionesPanel`.

### 3.2 `modelo.Especialidad` (`src/modelo/Especialidad.java`)
Representa una especialidad médica.
- **Componentes:** `String nombreEspecialidad`.
- **Usado en:** `EspecialidadDAO`, `ActualizacionDAO`, `EspecialidadPanel`, `ActualizacionesPanel`.

### 3.3 `modelo.ServicioMedico` (`src/modelo/ServicioMedico.java`)
Representa un servicio facturable del catálogo clínico.
- **Componentes:** `String descripcion`, `BigDecimal costoBase`.
- **Detalles clave:** usa `BigDecimal` para precisión exacta en montos monetarios en correspondencia con `DECIMAL(10,2)` de SQL Server.
- **Usado en:** `ServicioMedicoDAO`, `ActualizacionDAO`, `ServicioMedicoPanel`, `ActualizacionesPanel`.

### 3.4 `modelo.Medico` (`src/modelo/Medico.java`)
Representa un médico asociado a una especialidad.
- **Componentes:** `String nombreCompleto`, `String cedulaProfesional`, `int idEspecialidad`.
- **Usado en:** `MedicoDAO`, `ActualizacionDAO`, `MedicoPanel`, `ActualizacionesPanel`.

### 3.5 `modelo.Cita` (`src/modelo/Cita.java`)
Representa una cita médica programada o histórica.
- **Componentes:** `LocalDate fecha`, `LocalTime hora`, `String estado`, `String motivo`, `int idPaciente`, `int idMedico`.
- **Detalles clave:** separa fecha (`LocalDate`) y hora (`LocalTime`) en coincidencia con los tipos `DATE` y `TIME` de SQL Server.
- **Usado en:** `CitaDAO`, `ActualizacionDAO`, `CitaPanel`, `ActualizacionesPanel`.

### 3.6 `modelo.DetalleAtencion` (`src/modelo/DetalleAtencion.java`)
Representa un servicio aplicado dentro de una cita.
- **Componentes:** `BigDecimal subtotal`, `int idCita`, `int idServicio`.
- **Usado en:** `DetalleAtencionDAO`, `ActualizacionDAO`, `DetalleAtencionPanel`, `ActualizacionesPanel`.

### 3.7 `modelo.Opcion` (`src/modelo/Opcion.java`)
Objeto auxiliar para poblar `JComboBox<Opcion>` asociando un ID de base de datos con un texto legible.
- **Componentes:** `int id`, `String texto`.
- **Método sobrescrito:**
  - `public String toString()`: devuelve únicamente `texto` en lugar de la representación estándar del `record`, logrando que Swing muestre etiquetas limpias en los combos mientras la lógica extrae `op.id()`.
- **Usado en:** todos los DAO de listado para combos (`PacienteDAO`, `EspecialidadDAO`, `MedicoDAO`, `ServicioMedicoDAO`, `DetalleAtencionDAO`) y paneles con desplegables (`MedicoPanel`, `CitaPanel`, `DetalleAtencionPanel`, `ReporteCitasPanel`, `ActualizacionesPanel`).

### 3.8 `modelo.ResultadoTabla` (`src/modelo/ResultadoTabla.java`)
Contenedor genérico para resultados tabulares dinámicos que alimentan tanto `JTable` como `ReportePDF`.
- **Componentes:**
  - `String[] columnas`: nombres de encabezados obtenidos desde `ResultSetMetaData.getColumnLabel(...)` (respetando los alias `AS [...]` del SQL).
  - `List<Object[]> filas`: lista de renglones donde cada posición conserva su tipo real (`Integer`, `String`, `BigDecimal`) para ordenamiento numérico y formato monetario.
- **Usado en:** `ReporteDAO`, `EliminacionDAO`, `ActualizacionDAO`, `ReportePDF`, `ReporteBasePanel`, `ActualizacionBasePanel`, `EliminacionBasePanel`.

---

## 4. Capa `dao` — Acceso a datos y conexión (10 clases)

### 4.1 `dao.Conexion` (`src/dao/Conexion.java`)
Centraliza la configuración de conexión JDBC en memoria (servidor SQL, usuario y contraseña de la sesión activa) y provee conexiones nuevas mediante `DriverManager`.

- **Constantes y campos estáticos:**
  - `SERVIDOR_DEFAULT = "localhost\\SQL25"`: instancia local por defecto.
  - `BASE_DATOS = "ClinicaDb"`: nombre fijo de la base de datos.
  - `servidor`: inicia en `SERVIDOR_DEFAULT`; se mantiene entre cierres de sesión para no reescribir la IP del servidor en red.
  - `usuario`, `contrasena`: credenciales activas en memoria.
- **Métodos:**
  - `public static void configurarServidor(String srv)`: si `srv` es `null` o vacío restablece `SERVIDOR_DEFAULT`; en caso contrario guarda `srv.trim()`.
  - `public static void configurarCredenciales(String usr, String pass)`: almacena `usuario` y `contrasena` en memoria.
  - `public static void limpiarCredenciales()`: asigna `null` a `usuario` y `contrasena` al cerrar sesión o salir (conserva `servidor`).
  - `public static String getUsuario()`, `getServidor()`, `getBaseDatos()`: getters consultados por `LoginDialog` y `PrincipalFrame`.
  - `private static String construirUrl(String srv)`: construye `"jdbc:sqlserver://" + srv + ";databaseName=ClinicaDb;encrypt=true;trustServerCertificate=true;loginTimeout=15;"`.
  - `public static void probarConexion(String srv, String usr, String pass) throws SQLException`: abre una conexión de prueba usando parámetros locales **sin modificar** los campos estáticos; comprueba `test.isValid(5)` y lanza `SQLException` si no responde.
  - `public static Connection obtener() throws SQLException`: abre y devuelve una nueva `Connection` usando `servidor`, `usuario` y `contrasena` activos.

### 4.2 `dao.EspecialidadDAO` (`src/dao/EspecialidadDAO.java`)
Acceso a la tabla `Especialidades` para altas y combos.
- **Métodos:**
  - `public int insertar(Especialidad e) throws SQLException`: ejecuta `INSERT INTO Especialidades (NombreEspecialidad) VALUES (?)` dentro de transacción explícita con `Statement.RETURN_GENERATED_KEYS` y devuelve el `IdEspecialidad` generado (`0` si no se recuperó).
  - `public List<Opcion> listar() throws SQLException`: consulta `SELECT IdEspecialidad, NombreEspecialidad FROM Especialidades ORDER BY NombreEspecialidad` y devuelve `List<Opcion>` para `MedicoPanel` y `ActualizacionesPanel`.

### 4.3 `dao.PacienteDAO` (`src/dao/PacienteDAO.java`)
Acceso a la tabla `Pacientes` para altas y combos.
- **Métodos:**
  - `public int insertar(Paciente p) throws SQLException`: inserta `Nombre`, `Apellidos`, `FechaNacimiento` (convertido con `Date.valueOf`), `Telefono` y `Email` (enviando `null` real si `email` es nulo o está en blanco) dentro de transacción explícita y devuelve el ID generado.
  - `public List<Opcion> listar() throws SQLException`: lista pacientes ordenados por `Apellidos, Nombre`, formando etiquetas `"Apellidos, Nombre (ID X)"` para el combo de `CitaPanel` y `ActualizacionesPanel`.

### 4.4 `dao.ServicioMedicoDAO` (`src/dao/ServicioMedicoDAO.java`)
Acceso a la tabla `ServiciosMedicos` para altas y catálogos con precio base.
- **Métodos:**
  - `public int insertar(ServicioMedico s) throws SQLException`: inserta `Descripcion` y `CostoBase` (`ps.setBigDecimal`) en transacción y devuelve el ID generado.
  - `public List<Opcion> listar() throws SQLException`: reutiliza `listarConCosto()` devolviendo solo sus claves como `ArrayList<Opcion>`.
  - `public Map<Opcion, BigDecimal> listarConCosto() throws SQLException`: consulta `ServiciosMedicos` ordenado por `Descripcion` y devuelve un `LinkedHashMap<Opcion, BigDecimal>` (mantiene orden alfabético) donde cada etiqueta incluye `"Descripcion ($CostoBase)"` y el valor conserva el `BigDecimal` exacto para autocompletar subtotales en `DetalleAtencionPanel` y `ActualizacionesPanel`.

### 4.5 `dao.MedicoDAO` (`src/dao/MedicoDAO.java`)
Acceso a `Medicos` (unida con `Especialidades`) para altas y combos.
- **Métodos:**
  - `public int insertar(Medico m) throws SQLException`: inserta `NombreCompleto`, `CedulaProfesional` e `IdEspecialidad` en transacción y devuelve el ID generado.
  - `public List<Opcion> listar() throws SQLException`: realiza `INNER JOIN` entre `Medicos` y `Especialidades` ordenado por `NombreCompleto`, formando etiquetas `"NombreCompleto - NombreEspecialidad"` para `CitaPanel`, `ReporteCitasPanel` y `ActualizacionesPanel`.

### 4.6 `dao.CitaDAO` (`src/dao/CitaDAO.java`)
Acceso a la tabla `Citas` para registro y validación de conflictos de horario.
- **Métodos:**
  - `public int insertar(Cita c) throws SQLException`: inserta `Fecha` (`Date.valueOf`), `Hora` (enviada como texto y convertida en SQL con `CAST(? AS TIME)`), `Estado`, `Motivo`, `IdPaciente` e `IdMedico` dentro de transacción y devuelve el `IdCita` generado.
  - `public boolean existeCita(int idMedico, LocalDate fecha, LocalTime hora) throws SQLException`: comprueba si el médico ya tiene una cita activa (`Estado <> 'Cancelada' AND Estado <> 'No Asistió'`) en esa fecha y hora delegando en `existeHorario`.
  - `public boolean existeCitaPaciente(int idPaciente, LocalDate fecha, LocalTime hora) throws SQLException`: comprueba si el paciente ya tiene otra cita activa en esa fecha y hora (con cualquier médico) delegando en `existeHorario`.
  - `private boolean existeHorario(String sql, int id, LocalDate fecha, LocalTime hora) throws SQLException`: helper de solo lectura con `try-with-resources` que enlaza `id`, `fecha` y `hora`, ejecutando `SELECT 1` y devolviendo `rs.next()` (`true` = ocupado, `false` = libre).

### 4.7 `dao.DetalleAtencionDAO` (`src/dao/DetalleAtencionDAO.java`)
Acceso a `DetallesAtencion` y listado de citas habilitadas para cargar servicios.
- **Métodos:**
  - `public int insertar(DetalleAtencion d) throws SQLException`: dentro de la misma transacción (`setAutoCommit(false)`), primero ejecuta `SELECT Estado FROM Citas WHERE IdCita = ?`. Si la cita no existe o su estado es `'Finalizada'`, `'Cancelada'` o `'No Asistió'`, lanza `SQLException` provocando `rollback()`. Solo si pasa la verificación ejecuta `INSERT INTO DetallesAtencion (Subtotal, IdCita, IdServicio) VALUES (?, ?, ?)`, hace `commit()` y retorna el ID generado.
  - `public List<Opcion> listarCitas() throws SQLException`: consulta únicamente `Citas INNER JOIN Pacientes` (sin tocar `Medicos` ni `Especialidades`, garantizando compatibilidad con permisos de `MedicoTurno`), excluye `'Finalizada'`, `'Cancelada'` y `'No Asistió'`, formatea `Fecha` (estilo ISO `23`) y `Hora` (estilo `108`, `VARCHAR(5)` sin segundos), ordena de la más reciente a la más antigua y devuelve `List<Opcion>` con formato `"Cita X [Estado] - Fecha Hora - Apellidos, Nombre"`.

### 4.8 `dao.ReporteDAO` (`src/dao/ReporteDAO.java`)
Consultas dinámicas parametrizadas para los tres reportes del módulo de consultas y exportación PDF.
- **Métodos:**
  - `public ResultadoTabla agendaCitas(LocalDate desde, LocalDate hasta, String estado, Integer idMedico) throws SQLException`: une 4 tablas (`Citas`, `Pacientes`, `Medicos`, `Especialidades`) partiendo de `WHERE 1 = 1`; agrega dinámicamente condiciones `AND` para cada filtro no nulo usando `StringBuilder` y `List<Object> params`, y ordena por `c.IdCita`.
  - `public ResultadoTabla atenciones(LocalDate desde, LocalDate hasta, String paciente) throws SQLException`: une 5 tablas (`DetallesAtencion`, `Citas`, `Pacientes`, `Medicos`, `ServiciosMedicos`), aplica filtros opcionales de rango de fechas y búsqueda parcial `LIKE` sobre `(p.Nombre + ' ' + p.Apellidos)` usando `patron(paciente)`, y ordena por `d.IdDetalle`. La columna índice `5` es `Subtotal`.
  - `public ResultadoTabla pacientes(String texto) throws SQLException`: consulta `Pacientes LEFT JOIN Citas` (para incluir pacientes sin citas), calcula la edad exacta en SQL (`DATEDIFF(YEAR, ...)` ajustado con `CASE WHEN DATEADD(...) > CAST(GETDATE() AS DATE)` por si aún no cumple años), sustituye `Email` nulo con `ISNULL(p.Email, '')`, cuenta citas con `COUNT(c.IdCita)`, filtra opcionalmente por nombre completo o teléfono (`OR`), agrupa con `GROUP BY` y ordena por `p.IdPaciente`.
  - `private static String patron(String texto)`: escapa comodines propios de SQL Server (`[` → `[[]`, `%` → `[%]`, `_` → `[_]`) y envuelve entre `%...%` para búsquedas `LIKE` seguras.
  - `private ResultadoTabla consultar(String sql, List<Object> params) throws SQLException`: asigna cada parámetro con `ps.setObject(i + 1, ...)`, extrae encabezados mediante `ResultSetMetaData.getColumnLabel(...)` y recorre el `ResultSet` armando `ResultadoTabla`.

### 4.9 `dao.EliminacionDAO` (`src/dao/EliminacionDAO.java`)
Listados ordenados por ID (también reutilizados por `ActualizacionDAO`) y eliminaciones transaccionales para las 6 tablas.
- **Métodos de listado (todos delegan en `consultar(sql)` y colocan el `ID` en columna `0`):**
  - `public ResultadoTabla listarPacientes() throws SQLException`: lista `Pacientes` ordenado por `IdPaciente` (`ISNULL(Email, '')`, fecha ISO `23`).
  - `public ResultadoTabla listarCitas() throws SQLException`: une `Citas`, `Pacientes` y `Medicos` ordenado por `c.IdCita`.
  - `public ResultadoTabla listarDetalles() throws SQLException`: une `DetallesAtencion`, `Citas` (incluyendo `Estado Cita`) y `ServiciosMedicos` ordenado por `d.IdDetalle`.
  - `public ResultadoTabla listarMedicos() throws SQLException`: une `Medicos` y `Especialidades` ordenado por `m.IdMedico`.
  - `public ResultadoTabla listarEspecialidades() throws SQLException`: lista `Especialidades` ordenado por `IdEspecialidad`.
  - `public ResultadoTabla listarServicios() throws SQLException`: lista `ServiciosMedicos` ordenado por `IdServicio`.
- **Métodos de eliminación (todos delegan en `ejecutarEliminacion(sql, id)` y retornan filas afectadas):**
  - `public int eliminarPaciente(int id) throws SQLException`: `DELETE FROM Pacientes WHERE IdPaciente = ?`.
  - `public int eliminarCita(int id) throws SQLException`: `DELETE FROM Citas WHERE IdCita = ? AND Estado = 'Programada'` (solo citas programadas; borra detalles en cascada en BD).
  - `public int eliminarDetalle(int id) throws SQLException`: `DELETE FROM DetallesAtencion WHERE IdDetalle = ? AND EXISTS (SELECT 1 FROM Citas c WHERE c.IdCita = DetallesAtencion.IdCita AND c.Estado = 'Programada')`.
  - `public int eliminarMedico(int id) throws SQLException`: `DELETE FROM Medicos WHERE IdMedico = ?`.
  - `public int eliminarEspecialidad(int id) throws SQLException`: `DELETE FROM Especialidades WHERE IdEspecialidad = ?`.
  - `public int eliminarServicio(int id) throws SQLException`: `DELETE FROM ServiciosMedicos WHERE IdServicio = ?`.
- **Helpers privados:**
  - `private int ejecutarEliminacion(String sql, int id) throws SQLException`: ejecuta el `DELETE` dentro de transacción explícita (`setAutoCommit(false)`, `commit()`, `rollback()`, `setAutoCommit(true)` en `finally`) y devuelve `filas` afectadas.
  - `private ResultadoTabla consultar(String sql) throws SQLException`: ejecuta la consulta sin parámetros y construye `ResultadoTabla` usando `ResultSetMetaData`.

### 4.10 `dao.ActualizacionDAO` (`src/dao/ActualizacionDAO.java`)
Listados, consultas individuales por ID, validaciones de conflicto para edición y actualizaciones transaccionales de las 6 entidades.

- **Interfaz interna y campo:**
  - `@FunctionalInterface private interface Lector<T>`: declara `T leer(ResultSet rs) throws SQLException`, permitiendo pasar lambdas que lanzan `SQLException` al método genérico `obtener(...)`.
  - `private final EliminacionDAO listados = new EliminacionDAO()`: reutiliza los 6 listados sin duplicar SQL.
- **Listados delegados (`6` métodos):**
  - `listarPacientes()`, `listarCitas()`, `listarDetalles()`, `listarMedicos()`, `listarEspecialidades()`, `listarServicios()`: todos devuelven el `ResultadoTabla` de `listados`.
- **Lecturas por ID (delegan en `obtener(...)` y devuelven `null` si el registro ya no existe):**
  - `public Paciente obtenerPaciente(int id) throws SQLException`
  - `public Cita obtenerCita(int id) throws SQLException` (formatea `Hora` con `CONVERT(VARCHAR(5), Hora, 108)` y parsea con `LocalTime.parse`)
  - `public DetalleAtencion obtenerDetalle(int id) throws SQLException`
  - `public Medico obtenerMedico(int id) throws SQLException`
  - `public Especialidad obtenerEspecialidad(int id) throws SQLException`
  - `public ServicioMedico obtenerServicio(int id) throws SQLException`
  - `public String estadoDeCita(int idCita) throws SQLException`: consulta únicamente el `Estado` de una cita para validar bloqueos en edición de detalles.
- **Validaciones de conflicto en edición:**
  - `public boolean existeConflictoDeHorario(int idCitaActual, int idMedico, LocalDate fecha, LocalTime hora) throws SQLException`: busca otra cita activa (`IdCita <> ?`) del mismo médico en esa fecha/hora.
  - `public boolean existeConflictoPaciente(int idCitaActual, int idPaciente, LocalDate fecha, LocalTime hora) throws SQLException`: busca otra cita activa (`IdCita <> ?`) del mismo paciente en esa fecha/hora.
  - `private boolean existeConflicto(String sql, int idCitaActual, int idEntidad, LocalDate fecha, LocalTime hora) throws SQLException`: helper de solo lectura compartido por los dos métodos anteriores.
- **Actualizaciones transaccionales (todas devuelven filas afectadas):**
  - `public int actualizarPaciente(int id, Paciente p) throws SQLException`: actualiza los 5 campos, guardando `null` real cuando `email` es nulo o vacío.
  - `public int actualizarCita(int id, Cita c) throws SQLException`: actualiza `Fecha`, `Hora` (`CAST(? AS TIME)`), `Estado`, `Motivo`, `IdPaciente` e `IdMedico` únicamente si `WHERE IdCita = ? AND Estado <> 'Finalizada'`.
  - `public int actualizarDetalle(int id, DetalleAtencion d) throws SQLException`: actualiza `Subtotal` e `IdServicio` (mantiene `IdCita` fija) únicamente si `EXISTS (SELECT 1 FROM Citas c WHERE c.IdCita = DetallesAtencion.IdCita AND c.Estado <> 'Finalizada')`.
  - `public int actualizarMedico(int id, Medico m) throws SQLException`: actualiza `NombreCompleto`, `CedulaProfesional` e `IdEspecialidad`.
  - `public int actualizarEspecialidad(int id, Especialidad e) throws SQLException`: actualiza `NombreEspecialidad`.
  - `public int actualizarServicio(int id, ServicioMedico s) throws SQLException`: actualiza `Descripcion` y `CostoBase`.
- **Helper genérico:**
  - `private <T> T obtener(String sql, int id, Lector<T> lector) throws SQLException`: abre conexión/consulta con `id` en `?`; si `rs.next()` es `true` ejecuta `lector.leer(rs)`, de lo contrario devuelve `null`.

---

## 5. Capa `pdf` — Generación de reportes PDF (1 clase)

### 5.1 `pdf.ReportePDF` (`src/pdf/ReportePDF.java`)
Clase utilitaria estática que convierte cualquier `ResultadoTabla` en un archivo PDF con **iText 5**, en hoja carta horizontal, encabezados repetibles por página, efecto cebra y formato monetario mexicano.

- **Constantes (`private static final`):**
  - `MEXICO = Locale.of("es", "MX")` y `FORMATO_GENERACION = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")`.
  - Paleta (`BaseColor`): `COLOR_PRIMARIO` `(15, 23, 42)`, `COLOR_TEXTO` `(51, 65, 85)`, `COLOR_FILA_ALTERNA` `(241, 245, 249)`, `COLOR_PIE` `(100, 116, 139)`.
  - Fuentes (`Font` Helvetica): `FUENTE_TITULO` (18 Bold), `FUENTE_ENCABEZADO` (9 Bold blanco), `FUENTE_NORMAL` (9 Normal), `FUENTE_PIE` (8 Italic).
- **Métodos:**
  - `public static void generar(String ruta, String titulo, ResultadoTabla resultado, String resumen) throws DocumentException, IOException`: valida que `resultado != null` (si no, lanza `IllegalArgumentException`), crea `Document(PageSize.LETTER.rotate(), 30, 30, 35, 35)`, abre `FileOutputStream` con `try-with-resources`, vincula `PdfWriter`, agrega encabezado, tabla (si hay columnas, reemplazando nulos por arreglos/listas vacías) y pie. Envuelve la escritura en `try { ... } finally { if (documento.isOpen()) documento.close(); }` para garantizar cierre limpio ante fallos.
  - `private static void agregarEncabezado(Document documento, String titulo) throws DocumentException`: inserta el título centrado (respaldo `"Reporte"` si es `null`) y la marca de fecha/hora de generación alineada a la derecha.
  - `private static PdfPTable crearTabla(String[] columnas, List<Object[]> filas) throws DocumentException`: construye la `PdfPTable` al `100 %` de ancho con `setHeaderRows(1)` (repite encabezados en páginas nuevas), asigna anchos con `calcularAnchos`, pinta encabezados en azul marino y recorre las filas aplicando efecto cebra (`i % 2 == 1`), alineación derecha para `BigDecimal` o `Number`, y conversión segura mediante `formatear`.
  - `private static float[] calcularAnchos(String[] columnas, List<Object[]> filas)`: recorre cada columna buscando el texto más largo entre encabezado y celdas, y calcula el ancho relativo como `Math.min(largo, 24) + 6` (garantizando un rango acotado entre `6` y `30` para evitar columnas colapsadas o desbordadas).
  - `private static void agregarPie(Document documento, String resumen) throws DocumentException`: añade el texto resumen (conteo y/o total monetario) y la firma `"Sistema Clínico - Consultas y Reportes"` centrada en cursiva.
  - `private static String formatear(Object valor)`: retorna `""` para `null`, formato moneda mexicana ``String.format(MEXICO, "$%,.2f", valor)`` para `BigDecimal`, y `valor.toString()` para el resto de tipos.

---

## 6. Capa `vista` — Interfaz gráfica Swing (19 clases)

### 6.1 Jerarquía de clases en `vista`

La capa visual usa el patrón **Template Method** en cuatro clases base abstractas (`FormularioPanel`, `ReporteBasePanel`, `ActualizacionBasePanel` y `EliminacionBasePanel`) para estandarizar diseño, tablas, botones, manejo de errores SQL y recarga automática.

```mermaid
classDiagram
    JFrame <|-- PrincipalFrame
    JDialog <|-- LoginDialog
    JDialog <|-- EdicionDialog
    JPanel <|-- FormularioPanel
    JPanel <|-- ReportesPanel
    JPanel <|-- ReporteBasePanel
    JPanel <|-- ActualizacionesPanel
    JPanel <|-- ActualizacionBasePanel
    JPanel <|-- EliminacionesPanel
    JPanel <|-- EliminacionBasePanel

    FormularioPanel <|-- PacientePanel
    FormularioPanel <|-- EspecialidadPanel
    FormularioPanel <|-- ServicioMedicoPanel
    FormularioPanel <|-- MedicoPanel
    FormularioPanel <|-- CitaPanel
    FormularioPanel <|-- DetalleAtencionPanel

    ReporteBasePanel <|-- ReporteCitasPanel
    ReporteBasePanel <|-- ReporteAtencionesPanel
    ReporteBasePanel <|-- ReportePacientesPanel
```

---

### 6.2 Entrada principal, sesión y diálogo modal reutilizable

#### 6.2.1 `vista.PrincipalFrame` (`src/vista/PrincipalFrame.java`)
Ventana principal (`JFrame`) y punto de entrada del sistema. Organiza la aplicación con `BorderLayout` (`NORTH` barra superior unificada, `WEST` barra lateral de módulos, `CENTER` contenedor con `CardLayout`).

- **Campos principales:**
  - `cardLayout` y `contenedorCentral`: alternan módulos sin abrir ventanas nuevas.
  - `botonesMenu` (`LinkedHashMap<String, JButton>`): preserva el orden del menú y permite resaltar el botón activo.
- **Constructor y métodos:**
  - `public PrincipalFrame()`: configura título `"Sistema Clínico"`, tamaño `1080x680` (mínimo `960x620`), centrado y `EXIT_ON_CLOSE`; normaliza `Conexion.getUsuario()` con guarda contra `null`, invoca `cargarModulosPermitidos(...)` y ensambla barra superior, sidebar y área central.
  - `private JPanel crearBarraSuperior()`: construye la barra superior azul marino con borde inferior acento de `2 px`, título `"Clínica Médica"`, etiqueta `"Sesión activa: usuario (rol)"` y botón `"Sesión"` que al pulsarse calcula la coordenada `x` para alinear el `JPopupMenu` al borde derecho del botón.
  - `private JPopupMenu crearMenuSesion()`: arma el menú desplegable con `"Información de sesión"`, `"Probar conexión"`, separador, `"Cerrar sesión"` y `"Salir"`.
  - `private void mostrarInfoSesion()`: muestra en `JOptionPane` usuario SQL, rol legible, base de datos (`ClinicaDb`) y servidor activo.
  - `private void probarConexion()`: abre `Conexion.obtener()` y valida `test.isValid(5)`, informando conexión activa o error SQL.
  - `private void cerrarSesion()`: solicita confirmación (con `"Cancelar"` como opción predeterminada); si se confirma, ejecuta `Conexion.limpiarCredenciales()`, `dispose()` y difiere `SwingUtilities.invokeLater(PrincipalFrame::iniciarAplicacion)` para volver al login.
  - `private void salirSistema()`: solicita confirmación; si se confirma, limpia credenciales, libera ventana y termina con `System.exit(0)`.
  - `private String obtenerNombreRol(String usr)`: traduce `dbaclinica` → `"Administrador"`, `recepcionclinica` → `"Recepción"`, `medicoturno` → `"Médico en turno"`, y cualquier otro o `null` → `"Usuario"`.
  - `private void cargarModulosPermitidos(JPanel pnlMenu, String usr)`: registra los módulos correspondientes al rol (`esDba`, `esRecepcion`, `esMedico`), pasando `true`/`false` a `ActualizacionesPanel` y `EliminacionesPanel`. Si `botonesMenu.isEmpty()`, advierte `"Acceso Restringido"` y cierra con `System.exit(0)`; de lo contrario selecciona automáticamente el primer módulo.
  - `private void registrarModulo(JPanel pnlMenu, String nombre, JPanel panel)`: crea el botón estilizado del sidebar, lo asocia a `mostrarModulo(nombre)` y añade el panel como tarjeta en `contenedorCentral`.
  - `private void mostrarModulo(String nombre)`: llama a `cardLayout.show(contenedorCentral, nombre)` y pinta el botón activo con `COLOR_ACENTO` y los demás con `COLOR_PRIMARIO`.
  - `private static boolean autenticar()`: muestra `new LoginDialog().mostrar()`.
  - `private static void iniciarAplicacion()`: si `autenticar()` devuelve `true`, abre `PrincipalFrame`; si cancela, llama `Conexion.limpiarCredenciales()` y `System.exit(0)`.
  - `public static void main(String[] args)`: arranca la aplicación en el Event Dispatch Thread mediante `SwingUtilities.invokeLater(PrincipalFrame::iniciarAplicacion)`.

#### 6.2.2 `vista.LoginDialog` (`src/vista/LoginDialog.java`)
Diálogo modal (`JDialog`) de inicio de sesión y configuración de servidor SQL.

- **Constantes y campos:**
  - `PATRON_SERVIDOR`: expresión regular que permite host/IPv4 o IPv6 entre corchetes (`[::1]`), con instancia opcional (`\nombre`) o puerto opcional (`:puerto`), bloqueando espacios y caracteres peligrosos para la URL JDBC (`;`, `?`, `=`, `@`, saltos de línea).
  - `txtServidor` (inicializado con `Conexion.getServidor()`), `cmbUsuario` (editable con sugerencias `"DbaClinica"`, `"RecepcionClinica"`, `"MedicoTurno"`), `txtPass`, botones `btnVer`/`btnCancelar`/`btnIngresar`, `echoOriginal` y bandera `autenticado`.
- **Constructor y métodos:**
  - `public LoginDialog()`: configura diálogo modal no redimensionable (`DISPOSE_ON_CLOSE`), arma encabezado, formulario en `GridBagLayout` y botones, define `btnIngresar` como botón predeterminado (`Enter`) y registra un `WindowAdapter` (`windowOpened(WindowEvent e)`) que coloca el foco inicial en `txtPass`.
  - `public boolean mostrar()`: reinicia `autenticado = false`, muestra el diálogo bloqueando hasta que se cierre y devuelve el resultado.
  - `private void alternarVisibilidad()`: alterna `echoChar` de `txtPass` entre `(char) 0` (texto plano) y `echoOriginal`, cambiando el texto del botón entre `"Ver"` y `"Ocultar"`.
  - `private void intentarIngresar()`: valida que el servidor no esté vacío y cumpla `esServidorValido(servidor)`, que el usuario no esté vacío, y ejecuta `Conexion.probarConexion(servidor, usuario, password)` **antes** de mutar `Conexion`; solo si conecta guarda servidor y credenciales, marca `autenticado = true` y cierra con `dispose()`. Ante fallo muestra error y selecciona el texto de `txtPass` para reintentar.
  - `private static boolean esServidorValido(String servidor)`: rechaza `".."`, verifica `PATRON_SERVIDOR` y, si incluye `:puerto` fuera de corchetes IPv6, valida rango `1..65535`.
  - `private JButton crearBoton(String texto, Color fondo, Color letra, int ancho)`: factoría de botones estilizados del diálogo.

#### 6.2.3 `vista.EdicionDialog` (`src/vista/EdicionDialog.java`)
Diálogo modal genérico (`JDialog`) reutilizado por las 6 entidades editables de `ActualizacionesPanel`.

- **Campos:** `formulario` (`GridBagLayout`), `gbc`, contador `fila` y bandera `guardado`.
- **Constructor y métodos:**
  - `public EdicionDialog(Component padre, String titulo)`: obtiene la ventana ancestro con `SwingUtilities.getWindowAncestor(padre)` usando `ModalityType.APPLICATION_MODAL`, desactiva redimensionado e inserta el título del formulario.
  - `public void agregarFila(String etiqueta, JComponent campo)`: coloca una etiqueta fija en columna `0` y el componente de edición expandible (`300x34`) en columna `1`, incrementando `fila`.
  - `public boolean mostrar(BooleanSupplier alGuardar)`: agrega botones `"Cancelar"` y `"Guardar cambios"` (botón predeterminado). Al pulsar guardar invoca `alGuardar.getAsBoolean()`: únicamente si devuelve `true` marca `guardado = true` y cierra el diálogo; si devuelve `false` (validación fallida o error SQL), el diálogo permanece abierto para corregir. Empaqueta, centra sobre su padre y devuelve `guardado`.
  - `public void advertir(String mensaje)` y `public void informar(String mensaje)`: muestran cuadros de diálogo modales centrados sobre el propio `EdicionDialog`.
  - `private JButton crearBoton(String texto, Color fondo, Color letra)`: estiliza botones de `160x36`.

---

### 6.3 Plantilla de formularios y paneles de registro (altas)

#### 6.3.1 `vista.FormularioPanel` (`src/vista/FormularioPanel.java`)
Clase abstracta base de los 6 formularios de alta y **hoja de estilos centralizada** para toda la aplicación.

- **Constantes públicas compartidas:**
  - Colores: `COLOR_PRIMARIO` `(15, 23, 42)`, `COLOR_ACENTO` `(2, 132, 199)`, `COLOR_FONDO` (`WHITE`), `COLOR_ETIQUETA` `(51, 65, 85)`, `COLOR_BOTON_SECUNDARIO` `(226, 232, 240)`.
  - Fuentes (`Segoe UI`): `FUENTE_TITULO` (22 Bold), `FUENTE_SUBTITULO` (16 Bold), `FUENTE_BOTON` (14 Bold), `FUENTE_CAMPO` (14 Plain).
- **Constructor y métodos:**
  - `protected FormularioPanel(String titulo)`: configura `GridBagLayout` con márgenes `30/40`, coloca el título en el renglón `0` abarcando `2` columnas y registra un `ComponentAdapter` cuyo `componentShown(ComponentEvent e)` llama a `alMostrar()` cada vez que `CardLayout` muestra el panel.
  - `protected void alMostrar()`: gancho vacío que sobrescriben los formularios con combos dependientes de la BD.
  - `protected void agregarFila(String etiqueta, JComponent campo)`: añade etiqueta en columna `0` (`weightx = 0`) y campo (`260x34`) en columna `1` (`weightx = 1`), avanzando `filaActual`.
  - `protected void agregarBotones(String textoGuardar, Runnable alGuardar, Runnable alLimpiar)`: crea los botones `"Limpiar"` y de guardado enlazados con referencias de método (`this::guardar`, `this::limpiar`).
  - `private JButton crearBoton(String texto, Color fondo, Color letra)`: estiliza botones de `160x38`.
  - `protected void advertir(String mensaje)` e `protected void informar(String mensaje)`: muestran alertas de validación y éxito.
  - `protected void mostrarError(SQLException ex)`: traduce códigos SQL `2627`/`2601` (duplicado), `547` (validación/FK) y `229`/`230` (sin permisos).

#### 6.3.2 `vista.PacientePanel` (`src/vista/PacientePanel.java`)
Formulario de registro de pacientes (`extends FormularioPanel`).
- **Campos:** `txtNombre`, `txtApellidos`, `txtFechaNacimiento`, `txtTelefono`, `txtEmail` y `PacienteDAO dao`.
- **Constructor y métodos:**
  - `public PacientePanel()`: arma las 5 filas y enlaza `"Guardar Paciente"`.
  - `private void guardar()`: recorta espacios; valida obligatorios (`nombre`, `apellidos`, `fecha`, `telefono`), longitudes máximas (`50`, `50`, `15`, `100`), regex `[0-9-]+` para teléfono, fecha real del calendario con `LocalDate.parse`, y rango entre `1900-01-01` y `LocalDate.now()`. Inserta con `dao.insertar(new Paciente(...))`, informa el ID generado y llama `limpiar()`.
  - `private void limpiar()`: vacía los 5 campos y regresa el foco a `txtNombre`.

#### 6.3.3 `vista.EspecialidadPanel` (`src/vista/EspecialidadPanel.java`)
Formulario de registro de especialidades (`extends FormularioPanel`).
- **Campos:** `txtNombreEspecialidad` y `EspecialidadDAO dao`.
- **Constructor y métodos:**
  - `public EspecialidadPanel()`: arma la fila única y los botones.
  - `private void guardar()`: valida campo obligatorio y longitud máxima de `100` caracteres, inserta `new Especialidad(nombre)`, informa el ID y limpia.
  - `private void limpiar()`: limpia el campo y le devuelve el foco.

#### 6.3.4 `vista.ServicioMedicoPanel` (`src/vista/ServicioMedicoPanel.java`)
Formulario de registro de servicios médicos (`extends FormularioPanel`).
- **Campos:** `txtDescripcion`, `txtCostoBase` y `ServicioMedicoDAO dao`.
- **Constructor y métodos:**
  - `public ServicioMedicoPanel()`: arma las filas de descripción y costo base.
  - `private void guardar()`: valida obligatorios, longitud de descripción (`<= 100`), conversión a `BigDecimal`, monto `> 0`, máximo `2` decimales (`scale() <= 2`) y menor a `100,000,000` (acorde a `DECIMAL(10,2)`). Inserta `new ServicioMedico(...)`, informa el ID y limpia.
  - `private void limpiar()`: vacía ambos campos y enfoca `txtDescripcion`.

#### 6.3.5 `vista.MedicoPanel` (`src/vista/MedicoPanel.java`)
Formulario de registro de médicos (`extends FormularioPanel`).
- **Campos:** `txtNombreCompleto`, `txtCedulaProfesional`, `cmbEspecialidades` (`JComboBox<Opcion>`), `EspecialidadDAO` y `MedicoDAO`.
- **Constructor y métodos:**
  - `public MedicoPanel()`: arma las 3 filas y llama a `cargarEspecialidades()`.
  - `protected void alMostrar()`: vuelve a llamar a `cargarEspecialidades()` al entrar al módulo.
  - `private void cargarEspecialidades()`: limpia el combo, consulta `especialidadDAO.listar()` y deja `setSelectedIndex(-1)` para exigir selección explícita.
  - `private void guardar()`: valida obligatorios, longitudes (`100` y `20`), formato alfanumérico de cédula (`[a-zA-Z0-9]+`) y especialidad seleccionada; extrae `especialidadSeleccionada.id()`, inserta `new Medico(...)`, informa el ID y limpia.
  - `private void limpiar()`: vacía campos, reinicia el combo a `-1` y enfoca `txtNombreCompleto`.

#### 6.3.6 `vista.CitaPanel` (`src/vista/CitaPanel.java`)
Formulario de registro de citas médicas (`extends FormularioPanel`).
- **Constantes:** `FORMATO_HORA` (`DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)`, rechaza `24:00`) y `ESTADOS` (los 7 estados del `CHECK` SQL).
- **Campos:** `cmbPacientes`, `cmbMedicos`, `txtFecha`, `txtHora`, `cmbEstado`, `txtMotivo`, `PacienteDAO`, `MedicoDAO`, `CitaDAO`.
- **Constructor y métodos:**
  - `public CitaPanel()`: arma las 6 filas, prellena `txtFecha` con `LocalDate.now()` y carga combos de pacientes y médicos.
  - `protected void alMostrar()`: repone la fecha actual si `txtFecha` quedó vacía y recarga ambos combos.
  - `private void cargarPacientes()` y `private void cargarMedicos()`: recargan respectivamente `cmbPacientes` y `cmbMedicos` dejándolos en `-1`.
  - `private void guardar()`: valida campos obligatorios, motivo (`<= 200`), fecha real (`LocalDate.parse`) y hora estricta (`FORMATO_HORA`). Si el estado requiere horario no pasado (`requiereHorarioNoPasado`), impide fecha anterior a hoy u hora anterior a la actual hoy. Comprueba paciente y médico seleccionados; cuando la cita es activa (`!"Cancelada"` y `!"No Asistió"`), verifica traslapes con `dao.existeCita(...)` (médico) y `dao.existeCitaPaciente(...)` (paciente). Finalmente inserta `new Cita(...)`, informa ID y limpia.
  - `private static boolean requiereHorarioNoPasado(String estado)`: devuelve `true` para `"Programada"`, `"Confirmada"`, `"En Espera"` y `"En Consulta"`.
  - `private void limpiar()`: restablece `txtFecha` a hoy, vacía hora y motivo, reinicia combos a `-1`, selecciona `"Programada"` y enfoca `cmbPacientes`.

#### 6.3.7 `vista.DetalleAtencionPanel` (`src/vista/DetalleAtencionPanel.java`)
Formulario de registro de detalles de atención (`extends FormularioPanel`), único módulo accesible para `MedicoTurno` además de `DbaClinica`.
- **Campos:** `cmbCitas`, `cmbServicios`, `txtSubtotal`, `Map<Integer, BigDecimal> costosPorServicio`, `DetalleAtencionDAO` y `ServicioMedicoDAO`.
- **Constructor y métodos:**
  - `public DetalleAtencionPanel()`: arma las 3 filas, registra el `ActionListener` de `cmbServicios` que sugiere en `txtSubtotal` el costo base (`toPlainString()`) del servicio elegido, y carga citas y servicios.
  - `protected void alMostrar()`: recarga citas y servicios y limpia `txtSubtotal` para no arrastrar montos previos.
  - `private void cargarCitas()`: recarga `cmbCitas` desde `dao.listarCitas()` (solo citas activas no finalizadas/canceladas/no asistidas) dejándolo en `-1`.
  - `private void cargarServicios()`: consulta `servicioMedicoDAO.listarConCosto()`, llena primero `costosPorServicio.put(id, costo)` y luego agrega la opción al combo (evitando lecturas nulas en el listener del índice `0`), y deja el combo en `-1` y `txtSubtotal` vacío.
  - `private void guardar()`: valida cita y servicio seleccionados, subtotal obligatorio y `BigDecimal` positivo con `<= 2` decimales y `< 100,000,000`; inserta `new DetalleAtencion(...)`, informa ID y limpia.
  - `private void limpiar()`: reinicia combos a `-1`, vacía `txtSubtotal` y enfoca `cmbCitas`.

---

### 6.4 Módulo de Consultas y Reportes

#### 6.4.1 `vista.ReportesPanel` (`src/vista/ReportesPanel.java`)
Contenedor del módulo de reportes con un `JTabbedPane` de 3 pestañas.
- **Constructor y métodos:**
  - `public ReportesPanel()`: agrega título `"Consultas y Reportes"` y las 3 pestañas (`"Agenda de Citas"` → `ReporteCitasPanel`, `"Historial de Atenciones"` → `ReporteAtencionesPanel`, `"Directorio de Pacientes"` → `ReportePacientesPanel`). Conecta `pestanas.addChangeListener(...)` y un `ComponentAdapter` (`componentShown(ComponentEvent e)`) a `refrescarPestanaActual()`.
  - `private void refrescarPestanaActual()`: obtiene la pestaña activa y, si es `ReporteBasePanel`, llama a `reporte.alMostrar()`.

#### 6.4.2 `vista.ReporteBasePanel` (`src/vista/ReporteBasePanel.java`)
Clase abstracta base de los 3 reportes: provee rejilla dinámica de filtros, tabla con ordenamiento numérico y formato monetario, ejecución asíncrona segura con `SwingWorker` y exportación PDF.

- **Constante y campos clave:** `MEXICO = Locale.of("es", "MX")`, `panelFiltros`, `btnBuscar`, `btnLimpiar`, `btnPDF`, `lblResumen`, `ultimoResultado`, `consultaActiva` (`SwingWorker`), `secuenciaBusqueda` (`long`), `modeloTabla`, `tabla`, `scroll`.
- **Clases anónimas internas:**
  - `modeloTabla` (`DefaultTableModel`): sobrescribe `isCellEditable(int, int)` devolviendo `false` (solo lectura) y `getColumnClass(int)` inspeccionando el primer valor no nulo de la columna para que `TableRowSorter` ordene números/montos correctamente en lugar de alfabéticamente.
  - `SwingWorker<ResultadoTabla, Void>` dentro de `buscar()`: implementa `doInBackground()` (ejecuta `consulta.call()` fuera del EDT) y `done()` (actualiza la UI en el EDT descartando resultados si `isCancelled()` o `idConsulta != secuenciaBusqueda`).
  - `DefaultTableCellRenderer` dentro de `configurarTabla()`: sobrescribe `setValue(Object valor)` formateando `BigDecimal` con ``"$%,.2f"`` en `Locale` de México alineado a la derecha.
- **Constructor y métodos:**
  - `protected ReporteBasePanel()`: ensambla el panel de filtros, barra de botones (`Limpiar`, `Buscar`, `Exportar PDF`), tabla configurada y etiqueta de resumen inferior.
  - `protected abstract Callable<ResultadoTabla> prepararConsulta()` y `protected abstract void limpiarFiltros()`: contratos obligatorios de cada reporte hijo.
  - `protected String resumen(ResultadoTabla resultado)`: resumen por defecto (`"N registro(s) encontrado(s)"`).
  - `protected String tituloReporte()`: título por defecto (`"Reporte de Consultas"`), usado como encabezado y nombre sugerido del PDF.
  - `protected void alMostrar()`: limpia filtros silenciosamente (`limpiarFiltros()`) y lanza `buscar()` para mostrar siempre los registros completos actualizados.
  - `protected void agregarFiltro(String etiqueta, JComponent campo)`: acomoda los filtros automáticamente en 2 pares por renglón (`fila = totalFiltros / 2`, `columna = (totalFiltros % 2) * 2`).
  - `protected LocalDate leerFecha(JTextField campo, String nombre)`: devuelve `null` si está vacío o parsea `LocalDate` lanzando `IllegalArgumentException` si es inválida.
  - `protected void validarRango(LocalDate desde, LocalDate hasta)`: lanza `IllegalArgumentException` si `desde.isAfter(hasta)`.
  - `protected String textoONulo(JTextField campo)`: convierte texto vacío en `null`.
  - `protected void advertir(String mensaje)`: muestra diálogo de validación.
  - `protected final void buscar()`: obtiene la consulta mediante `prepararSeguro()`, cancela `consultaActiva` si sigue corriendo, incrementa `secuenciaBusqueda`, deshabilita los 3 botones (`Buscar`, `Limpiar`, `Exportar PDF`), muestra `"Consultando..."` y ejecuta el `SwingWorker`. Si ocurre `ExecutionException`, pone `ultimoResultado = null`, vacía `modeloTabla.setRowCount(0)`, limpia resumen y llama `mostrarError(...)`.
  - `private Callable<ResultadoTabla> prepararSeguro()`: captura `IllegalArgumentException` de validación en filtros, muestra advertencia y devuelve `null`.
  - `private void exportarPDF()`: exige resultados en `ultimoResultado`, abre `JFileChooser` en `Downloads` (o `user.home` si no existe), sugiere nombre saneado desde `tituloReporte()`, añade `.pdf` si falta, pide confirmación (`"Reemplazar"` / `"Cancelar"`, predeterminado `"Cancelar"`) si `archivo.exists()`, llama a `ReportePDF.generar(...)` y ofrece abrir el PDF con `Desktop.getDesktop().open(archivo)`.
  - `private void mostrarError(Throwable causa)`: traduce códigos `229`/`230` (sin permiso de consulta) o muestra el error genérico.
  - `private void configurarTabla()`: aplica fuentes, altura `26`, `AutoCreateRowSorter`, colores de encabezado y el renderer de `BigDecimal`.
  - `private void ajustarColumnas()`: mide ancho preferido de encabezados y celdas (tope `300 px` por columna) y activa `AUTO_RESIZE_ALL_COLUMNS` si el total cabe dentro de `1.25x` el ancho visible, o `AUTO_RESIZE_OFF` (con barra horizontal) si lo rebasa.
  - `private void estilarBoton(JButton btn, Color fondo, Color letra)`: estiliza botones de `130x34`.

#### 6.4.3 `vista.ReporteCitasPanel` (`src/vista/ReporteCitasPanel.java`)
Reporte **Agenda de Citas** (`extends ReporteBasePanel`).
- **Constantes:** `TODOS_LOS_ESTADOS`, `TODOS_LOS_MEDICOS` (`new Opcion(0, "Todos los médicos")`), `ESTADOS` (incluyendo opción `"Todos los estados"` al índice `0`).
- **Constructor y métodos:**
  - `public ReporteCitasPanel()`: agrega filtros `Desde`, `Hasta`, `Estado` y `Médico`.
  - `protected void alMostrar()`: ejecuta `limpiarFiltros()`, `recargarMedicos()` y `buscar()`.
  - `private void recargarMedicos()`: guarda el elemento previo, vacía y recarga `cmbMedico` desde `medicoDAO.listar()` (ignorando en silencio `SQLException` porque `buscar()` mostrará el error enseguida) y llama a `restaurarMedico(previo)`.
  - `private void restaurarMedico(Opcion previo)`: busca en el combo por `op.id() == previo.id()` (evitando perder la selección si cambió el nombre o especialidad del médico) o vuelve a `TODOS_LOS_MEDICOS`.
  - `protected Callable<ResultadoTabla> prepararConsulta()`: lee y valida rango de fechas, convierte índice `0` de estado o `id == 0` de médico a `null`, y devuelve `() -> dao.agendaCitas(...)`.
  - `protected void limpiarFiltros()`: limpia fechas, selecciona índice `0` en estado y `TODOS_LOS_MEDICOS`.
  - `protected String tituloReporte()`: devuelve `"Agenda de Citas"`.

#### 6.4.4 `vista.ReporteAtencionesPanel` (`src/vista/ReporteAtencionesPanel.java`)
Reporte **Historial de Atenciones** (`extends ReporteBasePanel`).
- **Constante:** `COLUMNA_SUBTOTAL = 5` (posición de `Subtotal` en `ReporteDAO.atenciones`).
- **Constructor y métodos:**
  - `public ReporteAtencionesPanel()`: agrega filtros `Desde`, `Hasta` y `Paciente (nombre)`.
  - `protected Callable<ResultadoTabla> prepararConsulta()`: valida rango de fechas y devuelve `() -> dao.atenciones(desde, hasta, paciente)`.
  - `protected String resumen(ResultadoTabla resultado)`: suma la columna `5` con `BigDecimal` (soportando `BigDecimal` y `Number`) y formatea `"%d servicio(s) registrado(s) - Total: $%,.2f"` en `Locale.of("es", "MX")` para mostrar al pie de la tabla y en el PDF.
  - `protected String tituloReporte()`: devuelve `"Historial de Atenciones"`.
  - `protected void limpiarFiltros()`: vacía `txtDesde`, `txtHasta` y `txtPaciente`.

#### 6.4.5 `vista.ReportePacientesPanel` (`src/vista/ReportePacientesPanel.java`)
Reporte **Directorio de Pacientes** (`extends ReporteBasePanel`).
- **Constructor y métodos:**
  - `public ReportePacientesPanel()`: agrega el filtro único `"Nombre o teléfono:"` (`txtBusqueda`).
  - `protected Callable<ResultadoTabla> prepararConsulta()`: obtiene `textoONulo(txtBusqueda)` y devuelve `() -> dao.pacientes(texto)`.
  - `protected void limpiarFiltros()`: vacía `txtBusqueda`.
  - `protected String tituloReporte()`: devuelve `"Directorio de Pacientes"`.

---

### 6.5 Módulos de Actualizaciones y Eliminaciones

#### 6.5.1 `vista.ActualizacionBasePanel` (`src/vista/ActualizacionBasePanel.java`)
Clase abstracta base con tabla de selección única y botones `"Refrescar"` / `"Editar seleccionado"` compartida por todas las pestañas de `ActualizacionesPanel`.

- **Clases anónimas internas:** `modeloTabla` (`isCellEditable` en `false`, `getColumnClass`), renderer de `BigDecimal` (`setValue`) y `MouseAdapter` (`mouseClicked`: abre edición al hacer doble clic sobre una fila).
- **Constructor y métodos:**
  - `protected ActualizacionBasePanel()`: ensambla botones, tabla configurada y barra inferior de resumen.
  - `protected abstract ResultadoTabla consultar() throws SQLException` y `protected abstract boolean editar(int id) throws SQLException`: contratos por entidad.
  - `public void alMostrar()`: consulta síncronamente, pobla `modeloTabla`, ajusta columnas y actualiza el resumen (o muestra error SQL).
  - `private void editarSeleccionado()`: valida que haya una fila seleccionada, convierte el índice visual al índice real con `tabla.convertRowIndexToModel(filaVista)`, lee el `ID` de la columna `0` e invoca `editar(id)`; solo recarga con `alMostrar()` si `editar(id)` devolvió `true`.
  - `public static void mostrarErrorSql(Component padre, SQLException ex)`: traduce códigos `2627`/`2601`, `547` y `229`/`230`; es `static` para reutilizarse también desde los diálogos `EdicionDialog`.
  - `private void configurarTabla()`, `private void ajustarColumnas()`, `private void estilarBoton(...)`: configuración visual equivalente a `ReporteBasePanel` con selección única y doble clic.

#### 6.5.2 `vista.ActualizacionesPanel` (`src/vista/ActualizacionesPanel.java`)
Módulo de actualización con `JTabbedPane` (2 pestañas para recepción; 6 pestañas para DBA) que coordina `ActualizacionDAO`, DAOs de catálogos y `EdicionDialog`.

- **Constantes:** `FORMATO_HORA` (`HH:mm` con `ResolverStyle.STRICT`), `LIMITE_MONTO` (`100,000,000`) y `ESTADOS` (los 7 estados de citas).
- **Constructor y refresco:**
  - `public ActualizacionesPanel(boolean esAdministrador)`: agrega siempre las pestañas anónimas de `"Pacientes"` y `"Citas"`; si `esAdministrador` es `true`, añade `"Detalles de Atención"`, `"Médicos"`, `"Especialidades"` y `"Servicios Médicos"`. Cada pestaña anónima de `ActualizacionBasePanel` implementa `consultar()` → `dao.listar*()` y `editar(int id)` → `editar*(id)`. Registra `ChangeListener` y `ComponentAdapter` (`componentShown(ComponentEvent e)`) apuntando a `refrescarPestanaActual()`.
  - `private void refrescarPestanaActual()`: llama `panel.alMostrar()` sobre la pestaña seleccionada.
- **Métodos de edición por entidad (devuelven `true` si la tabla debe refrescarse):**
  - `private boolean editarPaciente(int id) throws SQLException`: consulta `dao.obtenerPaciente(id)` (si es `null` llama `registroInexistente()`), precarga `EdicionDialog` con los 5 campos, aplica las mismas validaciones de `PacientePanel` y ejecuta `dao.actualizarPaciente(...)`.
  - `private boolean editarCita(int id) throws SQLException`: carga la cita y bloquea si está `"Finalizada"`; precarga combos de pacientes y médicos usando `seleccionar(...)`, valida obligatorios/motivo/fecha/hora estricta; aplica la regla `"no en el pasado"` (con `requiereHorarioNoPasado(estado)`) **solo si** cambió `fecha`, `hora` o `estado` (`cambioAgenda`), permitiendo corregir el motivo de citas vencidas; valida conflictos de médico y paciente en estados activos y ejecuta `dao.actualizarCita(...)`.
  - `private boolean editarDetalle(int id) throws SQLException`: consulta el detalle y bloquea si `dao.estadoDeCita(actual.idCita())` es `"Finalizada"`; muestra `txtCita` como campo no editable, carga servicios con su costo base, sugiere el nuevo costo al cambiar de servicio, valida monto con `leerMonto(...)` y ejecuta `dao.actualizarDetalle(...)`.
  - `private boolean editarMedico(int id) throws SQLException`: carga médico y especialidades, valida nombre, cédula alfanumérica (`<= 20`) y especialidad, y ejecuta `dao.actualizarMedico(...)`.
  - `private boolean editarEspecialidad(int id) throws SQLException`: carga especialidad, valida nombre obligatorio (`<= 100`) y ejecuta `dao.actualizarEspecialidad(...)`.
  - `private boolean editarServicio(int id) throws SQLException`: carga servicio, valida descripción (`<= 100`) y costo con `leerMonto(...)`, y ejecuta `dao.actualizarServicio(...)`.
- **Métodos auxiliares:**
  - `private BigDecimal leerMonto(EdicionDialog d, String texto, String nombreCampo)`: valida obligatoriedad, formato `BigDecimal`, `> 0`, `<= 2` decimales y `< LIMITE_MONTO`.
  - `private boolean resultado(EdicionDialog d, int filasAfectadas, String mensajeSinEfecto)`: si `filasAfectadas == 0` advierte y devuelve `false`; si actualizó informa éxito y devuelve `true`.
  - `private boolean registroInexistente()`: avisa que el registro ya no existe y devuelve `true` para forzar recarga de la tabla y retirar la fila obsoleta.
  - `private void seleccionar(JComboBox<Opcion> combo, int id)`: selecciona el ítem cuyo `id()` coincide con el buscado (o `-1`).
  - `private static boolean requiereHorarioNoPasado(String estado)`: devuelve `true` para `"Programada"`, `"Confirmada"`, `"En Espera"` y `"En Consulta"`.

#### 6.5.3 `vista.EliminacionBasePanel` (`src/vista/EliminacionBasePanel.java`)
Clase abstracta base con tabla y flujo seguro de eliminación compartida por todas las pestañas de `EliminacionesPanel`.

- **Constantes:** `MEXICO` y `COLOR_ELIMINAR` `(220, 38, 38)` (rojo para botón destructivo).
- **Clases anónimas internas:** `modeloTabla` (`isCellEditable` en `false`, `getColumnClass`) y renderer monetario de `BigDecimal` (`setValue`).
- **Constructor y métodos:**
  - `protected EliminacionBasePanel()`: crea barra superior con `"Actualizar"` y `"Eliminar seleccionado"`, configura la tabla y añade etiqueta de resumen.
  - `protected abstract ResultadoTabla consultar() throws SQLException` y `protected abstract int borrar(int id) throws SQLException`: contratos obligatorios.
  - Ganchos personalizables: `protected String mensajeSinEfecto()`, `protected String mensajeRestriccion()` (para error SQL `547`), `protected String advertenciaCascada()` (texto extra de confirmación cuando aplica cascada).
  - `public void alMostrar()`: recarga la tabla síncronamente y actualiza el conteo de registros.
  - `private void eliminarSeleccionado()`: exige fila seleccionada, traduce índice con `convertRowIndexToModel`, lee el `ID` de la columna `0`, arma el mensaje de confirmación incluyendo `advertenciaCascada()` si no está vacía, muestra `JOptionPane.showOptionDialog` con `"Cancelar"` como opción predeterminada (`opciones[1]`), ejecuta `borrar(id)`, distingue `filasAfectadas == 0` (`mensajeSinEfecto()`) vs. éxito y recarga la tabla con `alMostrar()`.
  - `private void mostrarError(SQLException ex, boolean esEliminacion)`: traduce `547` usando `mensajeRestriccion()` y `229`/`230` diferenciando si falló al consultar o al eliminar.
  - `private void configurarTabla()`, `private void ajustarColumnas()`, `private void estilarBoton(...)`: estilo y ajuste de columnas consistentes con el resto de tablas.

#### 6.5.4 `vista.EliminacionesPanel` (`src/vista/EliminacionesPanel.java`)
Módulo de eliminaciones con `JTabbedPane` (2 pestañas para recepción; 6 para DBA) respaldado por `EliminacionDAO`.

- **Constructor y métodos:**
  - `public EliminacionesPanel(boolean esAdministrador)`: registra siempre las pestañas anónimas de `EliminacionBasePanel` para:
    - `"Pacientes"` (`consultar` → `listarPacientes`, `borrar` → `eliminarPaciente`, `mensajeRestriccion` por citas registradas).
    - `"Citas"` (`consultar` → `listarCitas`, `borrar` → `eliminarCita`, `advertenciaCascada` avisando borrado de sus detalles, `mensajeSinEfecto` indicando que solo se borran citas en estado `Programada`).
    - Si `esAdministrador` es `true`, agrega:
      - `"Detalles de Atención"` (`listarDetalles`, `eliminarDetalle`, `mensajeSinEfecto` restringido a citas `Programada`).
      - `"Médicos"` (`listarMedicos`, `eliminarMedico`, `mensajeRestriccion` por citas registradas).
      - `"Especialidades"` (`listarEspecialidades`, `eliminarEspecialidad`, `mensajeRestriccion` por médicos asignados).
      - `"Servicios Médicos"` (`listarServicios`, `eliminarServicio`, `mensajeRestriccion` por detalles registrados).
    - Conecta `ChangeListener` y `ComponentAdapter` (`componentShown(ComponentEvent e)`) a `refrescarPestanaActual()`.
  - `private void refrescarPestanaActual()`: invoca `panel.alMostrar()` sobre la pestaña visible.

---

## 7. Reglas de negocio consolidadas y glosario técnico

### 7.1 Resumen de reglas de negocio implementadas

| Entidad / Módulo | Reglas validadas en el código |
|---|---|
| **Servidor SQL (`LoginDialog` / `Conexion`)** | Formato estricto de host/IPv4/IPv6 + `\instancia` o `:puerto` (`1..65535`); sin espacios ni `;`, `?`, `=`, `@`, `..`. Se prueba con `probarConexion` + `isValid(5)` antes de guardar estado estático. `limpiarCredenciales()` borra usuario/contraseña pero conserva `servidor`. |
| **Pacientes** | Nombre y apellidos obligatorios (`<= 50`); teléfono obligatorio (`<= 15`, `[0-9-]+`); email opcional (`<= 100`, vacío → `NULL` real en SQL); fecha de nacimiento real entre `1900-01-01` y hoy. No eliminable si tiene citas (`547`). |
| **Especialidades** | Nombre obligatorio (`<= 100`). No eliminable si tiene médicos asociados (`547`). |
| **Servicios Médicos** | Descripción obligatoria (`<= 100`); `CostoBase` en `BigDecimal` `> 0`, `<= 2` decimales y `< 100,000,000`. No eliminable si existe en `DetallesAtencion` (`547`). |
| **Médicos** | Nombre (`<= 100`), cédula alfanumérica (`<= 20`, `[a-zA-Z0-9]+`) y especialidad obligatorios. No eliminable si tiene citas (`547`). |
| **Citas** | Fecha real (`AAAA-MM-DD`), hora estricta `HH:mm` (`ResolverStyle.STRICT`, rechaza `24:00`), motivo obligatorio (`<= 200`), 7 estados válidos. En `Programada`, `Confirmada`, `En Espera` y `En Consulta` no admite fecha/hora pasada (en edición solo se exige si cambió fecha, hora o estado). Estados activos impiden doble cita al mismo horario tanto por **médico** como por **paciente**. Citas `Finalizada` no se editan. Solo se eliminan citas `Programada` (con aviso de cascada hacia detalles). |
| **Detalles de Atención** | Subtotal `BigDecimal` `> 0`, `<= 2` decimales y `< 100,000,000`. No se pueden agregar detalles a citas inexistentes, `Finalizada`, `Cancelada` ni `No Asistió` (verificado en combo y dentro de la transacción de `insertar`). No se pueden editar detalles de citas `Finalizada` ni cambiar `IdCita`. Solo se eliminan detalles de citas `Programada`. |
| **Reportes y PDF** | Al entrar a cualquier pestaña de reportes se limpian los filtros silenciosamente y se recargan todos los registros ordenados por ID ascendente (`IdCita`, `IdDetalle`, `IdPaciente`). Las búsquedas corren en `SwingWorker` cancelando consultas previas. Los PDFs se sugieren en `Downloads`, confirman antes de reemplazar y muestran formato moneda mexicana `es-MX`. |

### 7.2 Glosario rápido de conceptos Java 26 / Swing / JDBC usados

- **`record`:** clase inmutable de datos que genera constructor, accesores (`obj.campo()`), `equals`, `hashCode` y `toString` automáticamente (`src/modelo/*`).
- **`try-with-resources`:** bloque `try (...)` que cierra automáticamente `Connection`, `PreparedStatement`, `ResultSet` y `FileOutputStream` al salir, incluso si hay excepciones.
- **`PreparedStatement`:** sentencia SQL precompilada con marcadores `?` que evita inyección SQL y tipa correctamente fechas, números y nulos.
- **`ResultSetMetaData`:** metadatos del resultado SQL usados en `ReporteDAO` y `EliminacionDAO` para leer dinámicamente el número de columnas y los encabezados `AS [...]`.
- **`CardLayout`:** gestor de diseño de `PrincipalFrame` que apila todos los paneles en un solo espacio y muestra uno a la vez mediante su nombre.
- **`GridBagLayout` / `GridBagConstraints`:** gestor en cuadrícula flexible usado en `FormularioPanel`, `EdicionDialog`, `LoginDialog` y `ReporteBasePanel` para alinear etiquetas y campos.
- **`ComponentAdapter` (`componentShown`) y `ChangeListener`:** eventos de Swing que disparan `alMostrar()` automáticamente al cambiar de módulo en el sidebar o de pestaña en un `JTabbedPane`.
- **`SwingWorker`:** trabajador en segundo plano usado en `ReporteBasePanel` para ejecutar consultas SQL fuera del Event Dispatch Thread (EDT) sin congelar la interfaz.
- **`BooleanSupplier`, `Runnable` y `Callable`:** interfaces funcionales estándar de Java usadas para pasar lambdas limpias entre clases base y subclases (`EdicionDialog.mostrar`, `FormularioPanel.agregarBotones`, `ReporteBasePanel.prepararConsulta`).
- **`ResolverStyle.STRICT`:** modo estricto de `DateTimeFormatter` que rechaza horas límite inválidas como `24:00`.
- **`BigDecimal`:** tipo numérico de precisión exacta usado en montos de dinero para evitar errores de redondeo binario de `double`/`float` y coincidir con `DECIMAL(10,2)`.
- **`convertRowIndexToModel`:** método de `JTable` que traduce la fila visible tras ordenar columnas al índice real del `DefaultTableModel`, evitando editar o borrar el registro equivocado.
- **`DefaultTableCellRenderer`:** renderizador personalizado usado en las 3 tablas base para formatear celdas `BigDecimal` como moneda mexicana alineada a la derecha.
