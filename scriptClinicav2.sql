-- =====================================================================
-- SCRIPT DE INSTALACIÓN: Base de datos ClinicaDb
-- Estructura completa, restricciones, índices, usuarios y permisos.
-- Ejecutar en SSMS con una cuenta administradora (por ejemplo sa).
-- Requiere SQL Server 2017 o superior (por IDENTITY_CACHE = OFF).
-- =====================================================================

-- 1. CREAR BASE DE DATOS
IF NOT EXISTS (SELECT 1 FROM sys.databases WHERE name = N'ClinicaDb')
BEGIN
    CREATE DATABASE ClinicaDb;
END
GO

USE ClinicaDb;
GO

ALTER DATABASE SCOPED CONFIGURATION SET IDENTITY_CACHE = OFF;
GO

-- 2. CREAR TABLAS Y LLAVES FORÁNEAS
--    ON DELETE CASCADE solo en DetallesAtencion -> Citas.
--    Las demás llaves foráneas se mantienen en NO ACTION.

IF OBJECT_ID(N'dbo.Especialidades', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Especialidades (
        IdEspecialidad INT IDENTITY(1,1) PRIMARY KEY,
        NombreEspecialidad VARCHAR(100) NOT NULL UNIQUE
    );
END

IF OBJECT_ID(N'dbo.Pacientes', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Pacientes (
        IdPaciente INT IDENTITY(1,1) PRIMARY KEY,
        Nombre VARCHAR(50) NOT NULL,
        Apellidos VARCHAR(50) NOT NULL,
        FechaNacimiento DATE NOT NULL,
        Telefono VARCHAR(15) NOT NULL,
        Email VARCHAR(100) NULL
    );
END

IF OBJECT_ID(N'dbo.Medicos', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Medicos (
        IdMedico INT IDENTITY(1,1) PRIMARY KEY,
        NombreCompleto VARCHAR(100) NOT NULL,
        CedulaProfesional VARCHAR(20) NOT NULL UNIQUE,
        IdEspecialidad INT NOT NULL,
        CONSTRAINT FK_Medicos_Especialidades
            FOREIGN KEY (IdEspecialidad) REFERENCES dbo.Especialidades(IdEspecialidad)
    );
END

IF OBJECT_ID(N'dbo.ServiciosMedicos', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.ServiciosMedicos (
        IdServicio INT IDENTITY(1,1) PRIMARY KEY,
        Descripcion VARCHAR(100) NOT NULL,
        CostoBase DECIMAL(10,2) NOT NULL
    );
END

IF OBJECT_ID(N'dbo.Citas', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Citas (
        IdCita INT IDENTITY(1,1) PRIMARY KEY,
        Fecha DATE NOT NULL,
        Hora TIME(0) NOT NULL,
        Estado VARCHAR(20) NOT NULL DEFAULT 'Programada',
        Motivo VARCHAR(200) NOT NULL,
        IdPaciente INT NOT NULL,
        IdMedico INT NOT NULL,
        CONSTRAINT FK_Citas_Pacientes
            FOREIGN KEY (IdPaciente) REFERENCES dbo.Pacientes(IdPaciente),
        CONSTRAINT FK_Citas_Medicos
            FOREIGN KEY (IdMedico) REFERENCES dbo.Medicos(IdMedico)
    );
END

IF OBJECT_ID(N'dbo.DetallesAtencion', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.DetallesAtencion (
        IdDetalle INT IDENTITY(1,1) PRIMARY KEY,
        Subtotal DECIMAL(10,2) NOT NULL,
        IdCita INT NOT NULL,
        IdServicio INT NOT NULL,
        CONSTRAINT FK_DetallesAtencion_Citas
            FOREIGN KEY (IdCita) REFERENCES dbo.Citas(IdCita)
            ON DELETE CASCADE,
        CONSTRAINT FK_DetallesAtencion_ServiciosMedicos
            FOREIGN KEY (IdServicio) REFERENCES dbo.ServiciosMedicos(IdServicio)
    );
END
GO

-- 3. INTEGRIDAD DE DOMINIO, VALIDACIONES E ÍNDICES FILTRADOS
USE ClinicaDb;
GO

-- Posibles estados en los que puede estar una cita:
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CHK_EstadoCita')
BEGIN
    ALTER TABLE dbo.Citas
    ADD CONSTRAINT CHK_EstadoCita CHECK (
        Estado IN (
            'Programada',
            'Confirmada',
            'En Espera',
            'En Consulta',
            'Finalizada',
            'Cancelada',
            'No Asistió'
        )
    );
END

-- Evitar nombres de servicios médicos duplicados:
IF NOT EXISTS (SELECT 1 FROM sys.key_constraints WHERE name = N'UQ_DescripcionServicio')
BEGIN
    ALTER TABLE dbo.ServiciosMedicos
    ADD CONSTRAINT UQ_DescripcionServicio UNIQUE (Descripcion);
END

-- Asegurar que los costos y subtotales sean mayores a cero:
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CHK_CostoBasePositivo')
BEGIN
    ALTER TABLE dbo.ServiciosMedicos
    ADD CONSTRAINT CHK_CostoBasePositivo CHECK (CostoBase > 0);
END

IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name = N'CHK_SubtotalPositivo')
BEGIN
    ALTER TABLE dbo.DetallesAtencion
    ADD CONSTRAINT CHK_SubtotalPositivo CHECK (Subtotal > 0);
END

-- Garantizar ON DELETE CASCADE en DetallesAtencion -> Citas si la tabla ya existía antes:
DECLARE @fk SYSNAME;
DECLARE @sql NVARCHAR(MAX);
SELECT @fk = name
FROM sys.foreign_keys
WHERE parent_object_id = OBJECT_ID(N'dbo.DetallesAtencion')
  AND referenced_object_id = OBJECT_ID(N'dbo.Citas')
  AND delete_referential_action = 0;

IF @fk IS NOT NULL
BEGIN
    SET @sql = N'ALTER TABLE dbo.DetallesAtencion DROP CONSTRAINT ' + QUOTENAME(@fk) + N';';
    EXEC (@sql);
END

IF NOT EXISTS (
    SELECT 1
    FROM sys.foreign_keys
    WHERE parent_object_id = OBJECT_ID(N'dbo.DetallesAtencion')
      AND referenced_object_id = OBJECT_ID(N'dbo.Citas')
      AND delete_referential_action = 1)
BEGIN
    ALTER TABLE dbo.DetallesAtencion
    ADD CONSTRAINT FK_DetallesAtencion_Citas
    FOREIGN KEY (IdCita) REFERENCES dbo.Citas(IdCita)
    ON DELETE CASCADE;
END

-- Índice único condicional para SQL Server (un médico no puede tener dos citas activas en el mismo horario):
IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE name = N'UQ_Citas_Medico_Horario_Activo'
      AND object_id = OBJECT_ID(N'dbo.Citas'))
BEGIN
    CREATE UNIQUE NONCLUSTERED INDEX UQ_Citas_Medico_Horario_Activo
    ON dbo.Citas (IdMedico, Fecha, Hora)
    WHERE Estado <> 'Cancelada' AND Estado <> 'No Asistió';
END

-- Índice único condicional para SQL Server (un paciente no puede tener dos citas activas en el mismo horario):
IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE name = N'UQ_Citas_Paciente_Horario_Activo'
      AND object_id = OBJECT_ID(N'dbo.Citas'))
BEGIN
    CREATE UNIQUE NONCLUSTERED INDEX UQ_Citas_Paciente_Horario_Activo
    ON dbo.Citas (IdPaciente, Fecha, Hora)
    WHERE Estado <> 'Cancelada' AND Estado <> 'No Asistió';
END
GO

-- 4. LOGINS, USUARIOS Y PRIVILEGIOS EN ClinicaDb
--    IMPORTANTE: Las contraseñas incluidas son solo de ejemplo para desarrollo local.
--    Cámbialas antes de usar este script fuera de un entorno de pruebas.
USE ClinicaDb;
GO

-- 4.1 Crear logins en el servidor
IF NOT EXISTS (SELECT 1 FROM sys.server_principals WHERE name = N'DbaClinica')
    CREATE LOGIN DbaClinica WITH PASSWORD = 'AdminPassword123!';

IF NOT EXISTS (SELECT 1 FROM sys.server_principals WHERE name = N'RecepcionClinica')
    CREATE LOGIN RecepcionClinica WITH PASSWORD = 'RecepPassword123!';

IF NOT EXISTS (SELECT 1 FROM sys.server_principals WHERE name = N'MedicoTurno')
    CREATE LOGIN MedicoTurno WITH PASSWORD = 'MedPassword123!';
GO

-- 4.2 Crear usuarios en la base de datos
IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = N'DbaClinica')
    CREATE USER DbaClinica FOR LOGIN DbaClinica;

IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = N'RecepcionClinica')
    CREATE USER RecepcionClinica FOR LOGIN RecepcionClinica;

IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = N'MedicoTurno')
    CREATE USER MedicoTurno FOR LOGIN MedicoTurno;
GO

-- 4.3 Asignar roles y privilegios
-- Administrador: control total sobre la base de datos
ALTER ROLE db_owner ADD MEMBER DbaClinica;

-- Recepcionista: gestiona pacientes y citas (incluyendo bajas) y visualiza catálogos
GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.Pacientes TO RecepcionClinica;
GRANT SELECT, INSERT, UPDATE, DELETE ON dbo.Citas TO RecepcionClinica;
GRANT SELECT ON dbo.Medicos TO RecepcionClinica;
GRANT SELECT ON dbo.Especialidades TO RecepcionClinica;
GRANT SELECT ON dbo.ServiciosMedicos TO RecepcionClinica;
GRANT SELECT ON dbo.DetallesAtencion TO RecepcionClinica;

-- Médico: consulta citas/pacientes/servicios y registra detalles de atención
GRANT SELECT ON dbo.Citas TO MedicoTurno;
GRANT SELECT ON dbo.Pacientes TO MedicoTurno;
GRANT SELECT ON dbo.ServiciosMedicos TO MedicoTurno;
GRANT SELECT, INSERT ON dbo.DetallesAtencion TO MedicoTurno;
GO

-- 5. VERIFICACIÓN DE INSTALACIÓN
-- Solo DetallesAtencion -> Citas debe decir CASCADE; las demás, NO_ACTION.
SELECT OBJECT_NAME(parent_object_id)     AS TablaHija,
       OBJECT_NAME(referenced_object_id) AS TablaPadre,
       name                              AS Llave,
       delete_referential_action_desc    AS AlBorrarElPadre
FROM sys.foreign_keys
ORDER BY TablaHija;

-- Permisos DELETE: RecepcionClinica debe aparecer en Pacientes y Citas.
SELECT dp.name                 AS Usuario,
       OBJECT_NAME(p.major_id) AS Tabla,
       p.permission_name       AS Permiso
FROM sys.database_permissions p
JOIN sys.database_principals dp ON dp.principal_id = p.grantee_principal_id
WHERE p.permission_name = 'DELETE'
ORDER BY Usuario, Tabla;

-- Índices únicos filtrados activos en Citas (médico y paciente):
SELECT name AS Indice, filter_definition AS Filtro
FROM sys.indexes
WHERE object_id = OBJECT_ID(N'dbo.Citas')
  AND name IN (N'UQ_Citas_Medico_Horario_Activo', N'UQ_Citas_Paciente_Horario_Activo')
ORDER BY name;

-- Configuración IDENTITY_CACHE (debe devolver 0):
SELECT name, value
FROM sys.database_scoped_configurations
WHERE name = N'IDENTITY_CACHE';
GO
