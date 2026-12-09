-- =====================================================================
-- DATOS DE PRUEBA (OPCIONAL): Base de datos ClinicaDb
-- Ejecutar después de scriptClinicav2.sql si deseas poblar la base con
-- registros ficticios de ejemplo. No incluye casos de prueba de borrado.
-- =====================================================================

USE ClinicaDb;
GO

-- 1. Catálogo de Especialidades
IF NOT EXISTS (SELECT 1 FROM dbo.Especialidades WHERE NombreEspecialidad = 'Medicina General')
    INSERT INTO dbo.Especialidades (NombreEspecialidad) VALUES ('Medicina General');

IF NOT EXISTS (SELECT 1 FROM dbo.Especialidades WHERE NombreEspecialidad = 'Traumatología y Ortopedia')
    INSERT INTO dbo.Especialidades (NombreEspecialidad) VALUES ('Traumatología y Ortopedia');

IF NOT EXISTS (SELECT 1 FROM dbo.Especialidades WHERE NombreEspecialidad = 'Pediatría')
    INSERT INTO dbo.Especialidades (NombreEspecialidad) VALUES ('Pediatría');
GO

-- 2. Pacientes de ejemplo (datos ficticios)
IF NOT EXISTS (SELECT 1 FROM dbo.Pacientes WHERE Nombre = 'Luis' AND Apellidos = 'García')
    INSERT INTO dbo.Pacientes (Nombre, Apellidos, FechaNacimiento, Telefono, Email)
    VALUES ('Luis', 'García', '1990-05-12', '555-0101', 'luis.garcia@ejemplo.com');

IF NOT EXISTS (SELECT 1 FROM dbo.Pacientes WHERE Nombre = 'Ana' AND Apellidos = 'López')
    INSERT INTO dbo.Pacientes (Nombre, Apellidos, FechaNacimiento, Telefono, Email)
    VALUES ('Ana', 'López', '1995-11-20', '555-0102', NULL);
GO

-- 3. Médicos de ejemplo
DECLARE @idMedGeneral INT = (SELECT TOP 1 IdEspecialidad FROM dbo.Especialidades WHERE NombreEspecialidad = 'Medicina General');
DECLARE @idTrauma INT = (SELECT TOP 1 IdEspecialidad FROM dbo.Especialidades WHERE NombreEspecialidad = 'Traumatología y Ortopedia');

IF @idMedGeneral IS NOT NULL AND NOT EXISTS (SELECT 1 FROM dbo.Medicos WHERE CedulaProfesional = 'CED1234567')
    INSERT INTO dbo.Medicos (NombreCompleto, CedulaProfesional, IdEspecialidad)
    VALUES ('Dra. Elena Ramos', 'CED1234567', @idMedGeneral);

IF @idTrauma IS NOT NULL AND NOT EXISTS (SELECT 1 FROM dbo.Medicos WHERE CedulaProfesional = 'CED9876543')
    INSERT INTO dbo.Medicos (NombreCompleto, CedulaProfesional, IdEspecialidad)
    VALUES ('Dr. Carlos Soto', 'CED9876543', @idTrauma);
GO

-- 4. Catálogo de Servicios Médicos
IF NOT EXISTS (SELECT 1 FROM dbo.ServiciosMedicos WHERE Descripcion = 'Consulta Médica General')
    INSERT INTO dbo.ServiciosMedicos (Descripcion, CostoBase) VALUES ('Consulta Médica General', 500.00);

IF NOT EXISTS (SELECT 1 FROM dbo.ServiciosMedicos WHERE Descripcion = 'Radiografía de Torax')
    INSERT INTO dbo.ServiciosMedicos (Descripcion, CostoBase) VALUES ('Radiografía de Torax', 800.00);

IF NOT EXISTS (SELECT 1 FROM dbo.ServiciosMedicos WHERE Descripcion = 'Examen de Sangre Básico')
    INSERT INTO dbo.ServiciosMedicos (Descripcion, CostoBase) VALUES ('Examen de Sangre Básico', 450.00);

IF NOT EXISTS (SELECT 1 FROM dbo.ServiciosMedicos WHERE Descripcion = 'Consulta Especialista')
    INSERT INTO dbo.ServiciosMedicos (Descripcion, CostoBase) VALUES ('Consulta Especialista', 800.00);
GO

-- 5. Citas de ejemplo y detalles de atención
DECLARE @idPacLuis INT = (SELECT TOP 1 IdPaciente FROM dbo.Pacientes WHERE Nombre = 'Luis' AND Apellidos = 'García');
DECLARE @idPacAna INT = (SELECT TOP 1 IdPaciente FROM dbo.Pacientes WHERE Nombre = 'Ana' AND Apellidos = 'López');
DECLARE @idMedElena INT = (SELECT TOP 1 IdMedico FROM dbo.Medicos WHERE CedulaProfesional = 'CED1234567');
DECLARE @idMedCarlos INT = (SELECT TOP 1 IdMedico FROM dbo.Medicos WHERE CedulaProfesional = 'CED9876543');
DECLARE @idServRadio INT = (SELECT TOP 1 IdServicio FROM dbo.ServiciosMedicos WHERE Descripcion = 'Radiografía de Torax');
DECLARE @idServEsp INT = (SELECT TOP 1 IdServicio FROM dbo.ServiciosMedicos WHERE Descripcion = 'Consulta Especialista');
DECLARE @idCitaFinalizada INT;

IF @idPacLuis IS NOT NULL AND @idMedCarlos IS NOT NULL
   AND NOT EXISTS (SELECT 1 FROM dbo.Citas WHERE Fecha = '2026-09-15' AND Hora = '10:30:00' AND IdMedico = @idMedCarlos)
BEGIN
    INSERT INTO dbo.Citas (Fecha, Hora, Estado, Motivo, IdPaciente, IdMedico)
    VALUES ('2026-09-15', '10:30:00', 'Finalizada', 'Dolor agudo en rodilla derecha', @idPacLuis, @idMedCarlos);

    SET @idCitaFinalizada = SCOPE_IDENTITY();

    IF @idServEsp IS NOT NULL AND @idServRadio IS NOT NULL
    BEGIN
        INSERT INTO dbo.DetallesAtencion (Subtotal, IdCita, IdServicio)
        VALUES (800.00, @idCitaFinalizada, @idServEsp),
               (800.00, @idCitaFinalizada, @idServRadio);
    END
END

IF @idPacAna IS NOT NULL AND @idMedElena IS NOT NULL
   AND NOT EXISTS (SELECT 1 FROM dbo.Citas WHERE Fecha = '2026-09-16' AND Hora = '11:00:00' AND IdMedico = @idMedElena)
BEGIN
    INSERT INTO dbo.Citas (Fecha, Hora, Estado, Motivo, IdPaciente, IdMedico)
    VALUES ('2026-09-16', '11:00:00', 'Programada', 'Revisión anual y fatiga', @idPacAna, @idMedElena);
END
GO
