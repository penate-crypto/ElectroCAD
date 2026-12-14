# prompts (app eletrocad; diseño)

> Copia todo lo que está debajo de la línea y pégalo en AI Studio con el proyecto ElectroCAD abierto. Si puedes, adjunta también las imágenes de referencia `disenos/2-claro-profesional.png` (tema claro) y `disenos/3-industrial-voltaje.png` (tema oscuro).

---

Eres un diseñador de producto y desarrollador Android senior experto en Kotlin, Jetpack Compose y Material 3. Vas a aplicar el **nuevo sistema visual** de la app **ElectroCAD** (paquete `com.example`). Este prompt trata solo del **diseño**: no cambies la lógica de negocio, los cálculos ni la base de datos, salvo lo necesario para guardar la preferencia de tema. Todo el texto de la interfaz va en español.

La app tendrá **dos temas**:

- **Tema claro = "Claro Profesional"**: fondo blanco, tarjetas suaves, azul como color principal. Pensado para leerse bien al sol, en obra.
- **Tema oscuro = "Industrial Voltaje"**: negro carbón con amarillo de seguridad, títulos en mayúsculas, esquinas rectas y mucho contraste.

El usuario elige en **Ajustes → Apariencia**: **Claro**, **Oscuro** o **Según el sistema** (por defecto). La elección se guarda en DataStore y se aplica al instante, sin reiniciar la app. Elimina la línea actual `LightColorScheme = DarkColorScheme` de `ui/theme/Theme.kt` y desactiva el color dinámico (`dynamicColor = false`), para que siempre se vean estos dos temas.

## 1. Arquitectura del tema

1. Reescribe `ui/theme/Color.kt`, `Theme.kt` y `Type.kt`, y crea `Shape.kt` y `ElectroTheme.kt`.
2. Además del `ColorScheme` de Material 3, crea un `data class ElectroColors` con los tokens propios de la app (colores por sección, colores del plano, degradado o patrón del bloque destacado, etc.) y exponlo con un `CompositionLocal` (`LocalElectroColors`). Haz lo mismo con `ElectroStyle`, que guarda las diferencias de forma y estilo entre temas: radios, si los títulos van en mayúsculas, si las tarjetas llevan sombra o borde superior de color.
3. Accede siempre con `ElectroTheme.colors`, `ElectroTheme.style` y `MaterialTheme.typography`. **No dejes ningún color escrito directamente en las pantallas** (hoy hay muchos `Color(0xFF...)` en `CadEditorScreen.kt`, `LoadScheduleScreen.kt`, `BudgetAndMaterialsScreen.kt`, `ProjectsListScreen.kt`, `CadCanvasDrawer.kt` y `CadSymbolDrawer.kt`): sustitúyelos por tokens.
4. Barra de estado y barra de navegación del sistema: iconos oscuros en el tema claro y claros en el oscuro (`enableEdgeToEdge` con `SystemBarStyle` según el tema).
5. Transición suave (animación de color de unos 300 ms) al cambiar de tema.

## 2. Tokens de color

### 2.1 Tema claro — "Claro Profesional"

| Token | Valor | Uso |
|---|---|---|
| background | `#F5F7FB` | Fondo de pantallas |
| surface | `#FFFFFF` | Tarjetas, hojas inferiores, diálogos |
| surfaceVariant | `#F1F4F9` | Campos de texto, celdas, chips inactivos |
| outline (borde) | `#E3E8F0` | Bordes de 1 dp |
| onBackground / onSurface | `#0F172A` | Texto principal |
| onSurfaceVariant (texto secundario) | `#64748B` | Subtítulos, etiquetas, contadores |
| primary | `#2563EB` | Botones, chip activo, enlaces, foco |
| onPrimary | `#FFFFFF` | Texto e iconos sobre el color principal |
| primaryContainer | `#EFF6FF` | Fondo del resultado en la calculadora |
| error | `#DC2626` | Errores de validación |
| Bloque destacado "Proyecto" | degradado lineal 135° de `#2563EB` a `#4F46E5` | Tarjeta "Proyecto completo" en el inicio |
| Sombra de tarjetas | `0 4dp 14dp` con `#0F172A` al 6 % | Tarjetas y listas |

**Colores por sección** (íconos, contadores y acentos):

| Sección | Color | Fondo del ícono |
|---|---|---|
| Planos eléctricos | `#2563EB` | mismo color al 8 % |
| Calculadora eléctrica | `#EA580C` | mismo color al 8 % |
| Cuadro de carga | `#059669` | mismo color al 8 % |
| Presupuestos | `#7C3AED` | mismo color al 8 % |
| Proyecto | `#E11D48` | mismo color al 8 % |

En el tema claro, el ícono va **del color de la sección sobre su propio color muy suave** (8 % de opacidad).

### 2.2 Tema oscuro — "Industrial Voltaje"

| Token | Valor | Uso |
|---|---|---|
| background | `#141414` | Fondo de pantallas |
| surface | `#1E1E1E` | Tarjetas, hojas inferiores, diálogos |
| surfaceVariant | `#181818` | Campos de texto, celdas, chips inactivos |
| outline (borde) | `#2E2E2E` | Bordes de 1 dp |
| onBackground / onSurface | `#F5F5F4` | Texto principal |
| onSurfaceVariant (texto secundario) | `#A8A29E` | Subtítulos, etiquetas, contadores |
| primary | `#FACC15` (amarillo de seguridad) | Botones, chip activo, enlaces, foco |
| onPrimary | `#141414` | **Siempre texto oscuro sobre amarillo**, nunca blanco |
| primaryContainer | `#FACC15` al 7 % | Fondo del resultado en la calculadora |
| error | `#F87171` | Errores de validación |
| Bloque destacado "Proyecto" | franjas diagonales de advertencia a −45°: `#FACC15` y `#E5B800`, de 14 dp cada una, con texto `#141414` | Tarjeta "Proyecto completo" en el inicio |
| Sombra de tarjetas | ninguna | En su lugar se usan bordes y el borde superior de color |

**Colores por sección:**

| Sección | Color | Ícono |
|---|---|---|
| Planos eléctricos | `#FACC15` | cuadro **relleno** del color, ícono `#141414` |
| Calculadora eléctrica | `#FB923C` | cuadro relleno, ícono `#141414` |
| Cuadro de carga | `#4ADE80` | cuadro relleno, ícono `#141414` |
| Presupuestos | `#60A5FA` | cuadro relleno, ícono `#141414` |
| Proyecto | `#F87171` | cuadro relleno, ícono `#141414` |

En el tema oscuro, cada tarjeta de sección lleva además un **borde superior de 3 dp** del color de su sección.

## 3. Tipografía

- Fuentes: **Inter** (texto general), **Inter Display** (títulos) y **JetBrains Mono** (números, valores, unidades, fórmulas, cotas y contadores). Agrégalas con *Downloadable Google Fonts* (`androidx.compose.ui:ui-text-google-fonts`) o como archivos en `res/font`.
- Escala:

| Estilo | Fuente | Tamaño / interlineado | Peso |
|---|---|---|---|
| displaySmall (nombre de la app en bienvenida) | Inter Display | 34 / 40 sp | ExtraBold |
| headlineSmall (título de pantalla) | Inter Display | 22 / 28 sp | ExtraBold |
| titleMedium (título de tarjeta) | Inter Display | 15 / 20 sp | Bold |
| bodyLarge | Inter | 15 / 22 sp | Regular |
| bodyMedium | Inter | 13.5 / 19 sp | Regular |
| labelLarge (botones) | Inter | 16 sp | Bold |
| labelSmall (etiquetas, encabezados de sección) | Inter | 12 sp, espaciado 0.08 em, mayúsculas | SemiBold |
| Números y fórmulas | JetBrains Mono | 12–16 sp | Medium/SemiBold |

- **Tema oscuro (Industrial)**: los títulos (displaySmall, headlineSmall, titleMedium) van **en MAYÚSCULAS**. Hazlo con la bandera `ElectroTheme.style.uppercaseTitles` dentro de un componente `ElectroTitle`, no cambiando los textos a mano. En el tema claro los títulos van en formato normal.
- El nombre de la app se escribe "ElectroCAD" en el tema claro y "ELECTROCAD" en el oscuro.

## 4. Formas y espaciado

| Elemento | Tema claro | Tema oscuro |
|---|---|---|
| Botón principal | 16 dp | 8 dp |
| Tarjeta | 22 dp | 10 dp |
| Campo de texto, fila de lista, chip cuadrado | 14 dp | 8 dp |
| Cuadro del ícono de sección | 14 dp | 6 dp |
| Logo de la bienvenida | 32 dp | 14 dp, con sombra sólida desplazada 8 dp × 8 dp en `#3A3A3A` |
| Chips tipo píldora (pestañas) | 99 dp | 8 dp |

- Espaciado base de 4 dp: márgenes laterales de 18 dp; separación entre tarjetas de 10 dp; relleno interno de tarjetas de 14 dp; altura de botón principal de 52 dp; altura de campos de 44 dp; área táctil mínima de 48 dp.
- Íconos de trazo redondeado (Material Symbols *Rounded*, o *Outlined* en el tema oscuro), de 22 dp en tarjetas y 18 dp en barras.

## 5. Pantallas (seguir las imágenes de referencia)

### 5.1 Bienvenida
- Centrado vertical: logo (rayo) de 108 dp. En el tema claro va dentro de un cuadro con degradado `#3B82F6`→`#1D4ED8` y una sombra azul suave; en el oscuro, dentro de un cuadro amarillo sólido con el rayo `#141414`.
- Debajo: nombre de la app, subtítulo "Planos eléctricos unifilares, cálculos, cuadros de carga y presupuestos en un solo lugar." y 3 filas de características. Cada fila es una tarjeta pequeña con un punto del color de una sección.
- Abajo: botón principal a todo el ancho, "Comenzar →", y la versión de la app en texto secundario.
- Solo en el tema oscuro, al pie de la pantalla, una franja de advertencia diagonal amarilla y negra de 14 dp de alto.

### 5.2 Inicio
- Arriba: saludo en texto secundario ("Buenos días 👋" según la hora) y título "¿Qué vamos a crear?". A la derecha, un botón cuadrado de Ajustes (engranaje) con borde.
- **Bloque destacado "Proyecto completo"** a todo el ancho, con el fondo del token "Bloque destacado" del tema. Lleva el ícono de la sección, el subtítulo "Todo junto, listo para entregar" y tres píldoras de pasos: "1 Plano › 2 Cuadro de carga › 3 Presupuesto".
- Cuadrícula de 2 columnas con 4 tarjetas: **Planos eléctricos**, **Calculadora eléctrica**, **Cuadro de carga** y **Presupuestos**. Cada tarjeta tiene el ícono de su sección (estilo según el tema), el título, un subtítulo de una línea y un contador arriba a la derecha en JetBrains Mono ("8 planos", "15 fórmulas"…).
- Sección "RECIENTES" con el enlace "Ver todo" en el color principal, y filas con ícono, nombre y detalle.
- En tablets: 3 columnas y un ancho máximo de contenido de 840 dp.

### 5.3 Editor de plano
- Barra superior compacta: atrás, nombre del plano y nivel/escala debajo, deshacer, rehacer y exportar (el botón de exportar con el color principal).
- Lienzo con borde y esquinas según el tema, y cuadrícula sutil (color principal al 5 %).
- Barra de herramientas **flotante vertical** a la izquierda (seleccionar, muro, tubería, texto, capas), con la herramienta activa en el color principal. Indicador de zoom arriba a la derecha en JetBrains Mono.
- Hoja inferior "SÍMBOLOS" con chips de categoría (Focos, Interruptores, Tomas, Tableros) y una cuadrícula de 5 símbolos con vista previa; el símbolo elegido lleva un borde de 2 dp en el color principal.
- **Colores del plano por tema** (en `ElectroColors.plan`, usados también por `CadCanvasDrawer` y `CadSymbolDrawer`):

| Elemento | Claro | Oscuro |
|---|---|---|
| Fondo del lienzo | `#FFFFFF` | `#101010` |
| Muros | `#334155` | `#D6D3D1` |
| Focos / luminarias | `#D97706` | `#FACC15` |
| Interruptores (S, S2, S3V…) | `#7C3AED` | `#60A5FA` |
| Tomacorrientes | `#059669` | `#4ADE80` |
| Tablero y retornos | `#E11D48` | `#F87171` |
| Tubería (techo continua / piso punteada) | `#2563EB` | `#FB923C` |
| Nombres de ambientes | `#94A3B8` | `#57534E` |
| Selección | color principal + halo al 25 % | color principal + halo al 25 % |

- Los interruptores se dibujan con la letra **S** en negrita y su número como subíndice (S, S₂, S₃V, S₄V), con las letras de control (a, b, c…) a la derecha. Los focos son un círculo con una X y su letra de control.

### 5.4 Calculadora eléctrica
- Barra superior con atrás, título "Calculadora" y búsqueda.
- Pestañas tipo chip con desplazamiento horizontal (Ley de Ohm, Potencia, HP ↔ W, F. potencia, …).
- Tarjeta principal con el triángulo de la ley de Ohm (V arriba, I y R abajo, trazado en el color principal) y campos con la unidad a la derecha en texto secundario.
- **Campo de resultado** con borde de 2 dp del color principal, fondo `primaryContainer` y el valor en JetBrains Mono del color principal.
- Caja de fórmula con borde punteado y texto en JetBrains Mono, con el resultado resaltado en el color principal.
- Debajo, una cuadrícula de 2 columnas de accesos rápidos a otras fórmulas (nombre arriba y la fórmula en JetBrains Mono abajo).

### 5.5 Resto de pantallas
Aplica el mismo lenguaje a: listas de planos, cuadros de carga, presupuestos y proyectos; formularios; tablas del cuadro de carga y del presupuesto; diálogos; hojas inferiores; Ajustes; y la biblioteca de símbolos.

- **Tablas**: encabezado con fondo `surfaceVariant` y texto `labelSmall`, filas alternas, números alineados a la derecha en JetBrains Mono y totales en negrita con el color principal.
- **Estados vacíos**: ícono grande de la sección, texto corto y botón principal.
- **Snackbars y diálogos**: superficie del tema y botón de confirmar en el color principal.
- **Botón flotante "Nuevo…"**: extendido, con el color principal y texto `onPrimary`.

## 6. Ajustes → Apariencia

- Selector con 3 opciones (Claro / Oscuro / Según el sistema), cada una con una miniatura de vista previa: una tarjeta pequeña con los colores del tema.
- Guarda la opción en DataStore (`theme_mode`) y léela antes de pintar la primera pantalla, para que no se vea un parpadeo con el tema equivocado.

## 7. Accesibilidad

- Contraste mínimo de 4.5:1 en texto normal. En el oscuro, el texto sobre amarillo siempre es `#141414`. En el claro, el texto secundario `#64748B` sobre blanco cumple.
- Los colores de sección nunca son la única pista: siempre van con ícono y texto.
- Respeta la escala de fuente del sistema hasta 130 % sin que los textos se corten. Las tarjetas crecen en alto, no recortan.

## 8. Verificación

- `./gradlew assembleDebug` compila sin errores.
- Agrega vistas previas de Compose (`@Preview`) de Bienvenida, Inicio, Editor y Calculadora en **ambos temas**.
- Agrega pruebas de captura Roborazzi de esas 4 pantallas en claro y oscuro (8 capturas) y compáralas con las imágenes de referencia.
- Comprueba que no quede ningún `Color(0xFF…)` en las pantallas: todos los colores deben salir de `MaterialTheme.colorScheme`, `ElectroTheme.colors` o `ElectroTheme.colors.plan`.
- Al terminar, entrega la lista de archivos creados y modificados con un resumen de cada cambio.
