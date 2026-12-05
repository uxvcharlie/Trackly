# Trackly · Manual de Colores y Tipografía

Guía de identidad visual de **Trackly** para mantener la interfaz consistente, accesible (WCAG AA) y completamente dinámica entre **Modo Oscuro** y **Modo Claro**.

## 1. Identidad de marca

- **Color principal:** **Vino `#8A3D3D`** en ambos modos. Se reserva para acciones primarias (`Entrar`, `Guardar`, `Presupuesto`, `Reporte PDF`), la barra de progreso, la pestaña activa y el acento de marca.
- **Modo Oscuro (*Grafito & Vino*):** tema por defecto. Superficies cálidas en grafito (`#1A1918` / `#232120`) con texto crema (`#E8E2D6`) y acento de marca durazno cálido (`#D9A58F`).
- **Modo Claro (*Crema & Vino*):** alineado con la paleta de los reportes PDF (`trackly_reporte_mensual.jrxml`). Fondo crema suave (`#F3EEE6`), tarjetas marfil (`#FAF7F2`), campos blancos (`#FFFFFF`) y tinta grafito (`#1F1D1C`), con el vino `#8A3D3D` como protagonista de marca y acciones.

---

## 2. Tokens semánticos CSS (`trackly.css`)

Todos los colores se declaran en `.root` (Modo Oscuro) y se sobreescriben al activar la clase `.tema-claro` en `.root.tema-claro` / `.dialog-pane.tema-claro`. Ningún control debe usar colores fijos fuera de estos tokens.

### Identidad Vino

| Token | Oscuro (*Grafito & Vino*) | Claro (*Crema & Vino*) | Uso |
|---|---|---|---|
| `-tk-vino` | `#8A3D3D` | `#8A3D3D` | Botón primario, barra de progreso y pestaña activa |
| `-tk-vino-hover` | `#9C4747` | `#743131` | Hover en botón primario |
| `-tk-vino-activo` | `#743131` | `#5E2626` | Estado presionado (`:pressed`) |
| `-tk-vino-suave` | `rgba(138, 61, 61, 0.24)` | `rgba(138, 61, 61, 0.12)` | Selección de filas en tablas y listas |
| `-tk-sobre-vino` | `#F3EDE2` | `#FDFAF5` | Texto sobre botones y controles en vino |
| `-tk-marca` | `#D9A58F` | `#8A3D3D` | Wordmark `Trackly`, `.totales` y `Hyperlink` |
| `-tk-marca-hover` | `#ECC3AE` | `#6E2E2E` | Hover en enlaces |
| `-tk-foco` | `#C78A75` | `#8A3D3D` | Borde de foco por teclado (`:focused`) |

### Superficies y bordes

| Token | Oscuro (*Grafito & Vino*) | Claro (*Crema & Vino*) | Uso |
|---|---|---|---|
| `-tk-fondo` | `#1A1918` | `#F3EEE6` | Lienzo base de ventanas y `ScrollPane` |
| `-tk-superficie` | `#232120` | `#FAF7F2` | Tarjetas (`.tarjeta`, `.dato`), barra superior y tablas |
| `-tk-campo` | `#2B2928` | `#FFFFFF` | Campos de entrada, combos, `DatePicker` y `.btn-secundario` |
| `-tk-sutil` | `#34312F` | `#EAE3D7` | Cabeceras de tabla, pestaña activa, hover suave y pistas |
| `-tk-borde` | `#34312F` | `#DDD5C7` | Borde estándar `1px` y líneas horizontales de gráficas |
| `-tk-borde-campo` | `#46423F` | `#C8BEB0` | Borde de campos editables y botones secundarios |

### Tipografía y estados semánticos

| Token | Oscuro (*Grafito & Vino*) | Claro (*Crema & Vino*) | Uso |
|---|---|---|---|
| `-tk-texto` | `#E8E2D6` | `#1F1D1C` | Texto principal, títulos y cifras |
| `-tk-texto-secundario` | `#B2ABA0` | `#625C54` | Etiquetas de KPI (`.dato-titulo`), `.ayuda` y ejes |
| `-tk-placeholder` | `#9A9387` | `#857E74` | `promptText` de campos |
| `-tk-exito` | `#9FB48A` | `#4A6B3A` | Ingresos, guardado exitoso (`.exito`) |
| `-tk-error` | `#D9897A` | `#A83B32` | Saldos negativos (`.negativo`), `.mensaje` y `.campo-error` |
| `-tk-aviso` | `#D8AD60` | `#8A6320` | Alertas preventivas y pendientes (`.aviso`) |
| `-tk-tooltip-fondo` | `#34312F` | `#232120` | Fondo de `Tooltip` |
| `-tk-tooltip-texto` | `#E8E2D6` | `#F3EEE6` | Texto de `Tooltip` |

### Paleta categórica de gráficas (7 tonos)

Compartida en ambos modos (con borde de `PieChart` ligado a `-tk-fondo`):

1. `#8A3D3D` — Vino (serie principal)
2. `#B07D56` — Terracota / Ámbar (y barras de `BarChart`)
3. `#6B7F56` — Oliva
4. `#587285` — Pizarra
5. `#A69254` — Ocre
6. `#7D5B4B` — Cacao
7. `#8A8377` — Piedra

---

## 3. Sistema tipográfico UI/UX

Las fuentes van empaquetadas en `src/main/resources/com/example/trackly/fonts/` (licencia SIL OFL) y se cargan al iniciar la app desde `Tema.cargarFuentes()`, para que Trackly se vea igual en Linux, Windows y macOS:

| Rol | Fuente empaquetada (familia JavaFX) | Clases CSS | Uso |
|---|---|---|---|
| **Marca y títulos** | `Fraunces SemiBold` | `.marca`, `.titulo` | Nombre `Trackly`, encabezados de pantalla y mes en Inicio |
| **Interfaz general** | `IBM Plex Sans` (Regular y Bold) | `.root`, `.subtitulo`, `.dato-titulo`, `.ayuda`, `.button` | Formularios, etiquetas, botones, pestañas, tablas de texto y diálogos |
| **Cifras y datos tabulares** | `IBM Plex Mono` (Regular y Bold) | `.dato-valor`, `.cifra`, `.totales`, `.mono`, `.col-num`, `.col-monto`, `.campo-num` | Montos (`C$`), fechas (`dd/MM/yyyy`), horas (`24 h`) y totales |

---

## 4. Convenciones para el equipo

1. **Nada de `style="..."` inline en FXML ni `setStyle(...)` con colores fijos en Java.** Usar siempre clases semánticas de `trackly.css` (`.subtitulo`, `.ayuda`, `.btn-secundario`, `.campo-num`, `.col-num`, `.col-monto`, `.campo-error`).
2. **Ventanas y diálogos siempre pasan por `Tema`:**
   - Toda `Scene` nueva usa `Tema.aplicar(scene)`.
   - Todo `Alert`, `Dialog` o `TextInputDialog` usa `Tema.aplicar(dialogo)` antes de `showAndWait()`.
3. **Persistencia automática:** el botón **Modo claro / Modo oscuro** (disponible en el login y en la barra superior) llama a `Tema.alternar()`, actualiza al instante todas las ventanas abiertas y guarda la elección con `java.util.prefs.Preferences`.
