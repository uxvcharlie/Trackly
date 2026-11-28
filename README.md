# Trackly

Tablero personal de escritorio: finanzas, recordatorios con pagos y horario en un solo lugar. Programación de Escritorio, UAM.

**Tecnología:** JavaFX 21, Hibernate 7.4, PostgreSQL y jBCrypt (Java 21, Maven).

## Cómo correrlo

1. Crear la base y las tablas (una vez, cada quien en su PostgreSQL):

   ```bash
   psql -U postgres -h localhost -c "CREATE DATABASE bdtrackly"
   psql -U postgres -h localhost -d bdtrackly -f tablero.sql
   ```

2. La clave de PostgreSQL va en una variable de entorno, nunca en el código (ver `.env.example`):

   ```bash
   export DB_PASSWORD=tu_clave
   ```

   En IntelliJ: Run → Edit Configurations → Environment variables → `DB_PASSWORD=tu_clave`.

3. Ejecutar:

   ```bash
   mvn javafx:run
   ```

## Respaldo en la nube (Supabase)

En Finanzas, **Respaldar en la nube** sube los movimientos del mes filtrado (o del mes actual) a Supabase con un POST, y **Ver respaldo** los trae con un GET. Se usa la API REST de Supabase directo con `HttpClient`, sin SDK.

1. Crear un proyecto en [supabase.com](https://supabase.com) y correr `supabase/respaldo.sql` en el SQL Editor.
2. Copiar `.env.example` como `.env` en la carpeta del proyecto y poner la URL y la publishable key (Project Settings → API). El `.env` no se sube al repo; se pasa por privado al grupo.

   ```bash
   cp .env.example .env
   ```

   La app lee primero las variables de entorno y, si no están, el `.env`. Sin Supabase configurado la app funciona igual; solo los botones de la nube avisan que falta.

Los mismos dos pedidos con curl:

```bash
# POST: subir un movimiento
curl -X POST "$SUPABASE_URL/rest/v1/respaldo_movimientos" \
  -H "apikey: $SUPABASE_KEY" -H "Authorization: Bearer $SUPABASE_KEY" \
  -H "Content-Type: application/json" -H "Prefer: return=minimal" \
  -d '[{"id_local":1,"correo":"yo@uam.edu.ni","mes":"2026-11","fecha":"2026-11-28","tipo":"GASTO","categoria":"Comida","monto":120.00,"nota":"Almuerzo"}]'

# GET: traer lo respaldado de un mes
curl "$SUPABASE_URL/rest/v1/respaldo_movimientos?correo=eq.yo%40uam.edu.ni&mes=eq.2026-11&select=*" \
  -H "apikey: $SUPABASE_KEY" -H "Authorization: Bearer $SUPABASE_KEY"
```

## Cómo se organiza

```text
src/main/java/com/example/trackly/
├── database/    JPAUtil, Sesion
├── model/       entidades
├── dao/         un DAO por tabla
├── servicio/    cuentas del Inicio, avisos y reporte PDF
│   └── web/     cliente REST de Supabase y respaldo en la nube
└── controller/  un controlador por pantalla
src/main/resources/com/example/trackly/   FXML y CSS
src/main/resources/com/example/trackly/reportes/   reportes de JasperReports (.jrxml)
tablero.sql                               script de la base
supabase/respaldo.sql                     tabla del respaldo en Supabase
```

## Reporte mensual (JasperReports)

El botón **Reporte PDF** de la barra superior guarda el reporte del mes en PDF:

- Resumen: presupuesto, gastado, ingresos, pagos pendientes, disponible y proyección a fin de mes (las mismas cuentas del Inicio, salen de `ResumenMes`).
- Movimientos del mes agrupados por categoría, con subtotales y balance.
- Gráficas de gastos por categoría y por materia.
- Recordatorios del mes (pagados, pendientes y atrasados) y el horario con lo gastado en cada clase.

| Archivo | Qué es |
|---|---|
| `reportes/trackly_reporte_mensual.jrxml` | reporte principal |
| `reportes/trackly_recordatorios.jrxml` | subreporte de recordatorios |
| `reportes/trackly_horario.jrxml` | subreporte del horario |
| `servicio/ReporteMensual.java` | compila los `.jrxml`, los llena con la conexión de Hibernate y exporta el PDF |

Para editarlos en Jaspersoft Studio 7.0.8:

1. Crear un Data Adapter llamado `Trackly` (PostgreSQL, `jdbc:postgresql://localhost:5432/bdtrackly`, usuario `postgres`).
2. Abrir los tres `.jrxml` y compilar primero los dos subreportes (crean los `.jasper`, que no se suben).
3. Previsualizar el principal con el `ID_USUARIO` propio. En Studio las tarjetas del resumen salen con "—" porque esos valores los manda la app.

## Cómo trabajamos

- Una rama por módulo: `finanzas`, `recordatorios`, `horario`, `inicio`.
- Antes de empezar: `git pull` en `main` y `git merge main` en la rama propia.
- Entidades, DAO y `tablero.sql` los cambia quien lleva la base. Si hace falta algo nuevo, se pide.
- Mensajes de commit con formato convencional: `feat(finanzas): guardar gasto con clase`.
- No se sube nada de claves ni configuración local (`.gitignore`).
