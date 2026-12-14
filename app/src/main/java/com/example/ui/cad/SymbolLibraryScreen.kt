package com.example.ui.cad

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SymbolLibraryScreen(
    onBack: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf("ILUMINACION") }
    var searchQuery by remember { mutableStateOf("") }

    val categories = listOf(
        "ILUMINACION" to "Iluminación",
        "INTERRUPTORES" to "Interruptores",
        "TOMACORRIENTES" to "Tomacorrientes",
        "DISPOSITIVOS_ESPECIALES" to "Especiales",
        "CANALIZACION" to "Canalización",
        "DISTRIBUCION" to "Distribución"
    )

    val symbolsMap = mapOf(
        "ILUMINACION" to listOf(
            SymbolInfo("LAMP", "Lámpara de Techo", "Punto de luz incandescente standard para plafón."),
            SymbolInfo("LED_LAMP", "Lámpara LED", "Lámpara dicroica o panel LED de alta eficiencia."),
            SymbolInfo("REFLECTOR", "Reflector", "Reflector/Proyector halógeno exterior o jardín."),
            SymbolInfo("EMERGENCY_LAMP", "Lámpara de Emergencia", "Luminaria autónoma de doble foco."),
            SymbolInfo("CEILING_FAN", "Ventilador de Techo", "Extractor o ventilador con luminaria."),
            SymbolInfo("WALL_FAN", "Ventilador de Pared", "Soplador de aire adosado a muro."),
            SymbolInfo("EXTRACTOR", "Extractor", "Extractor mecánico para baño o cocina.")
        ),
        "INTERRUPTORES" to listOf(
            SymbolInfo("SWITCH_SIMPLE", "Interruptor Simple", "Interruptor de 1 polo para controlar un circuito."),
            SymbolInfo("SWITCH_DOUBLE", "Interruptor Doble", "Caja con 2 posiciones/módulos independientes."),
            SymbolInfo("SWITCH_TRIPLE", "Interruptor Triple", "Caja con 3 posiciones/módulos independientes."),
            SymbolInfo("SWITCH_3WAY", "Interruptor de 3 Vías (Conmutable)", "Apagador tipo escalera o conmutable."),
            SymbolInfo("SWITCH_4WAY", "Interruptor de 4 Vías (Cruzamiento)", "Apagador intermedio conmutable de 4 bornes.")
        ),
        "TOMACORRIENTES" to listOf(
            SymbolInfo("OUTLET_SIMPLE", "Tomacorriente Simple", "Toma de fuerza monofásica duplex simple."),
            SymbolInfo("OUTLET_DOUBLE", "Tomacorriente Doble", "Toma duplex de pared estándar."),
            SymbolInfo("OUTLET_GFCI", "Tomacorriente GFCI", "Protección de falla a tierra para baños/cocina."),
            SymbolInfo("OUTLET_240V", "Tomacorriente 240 V", "Toma de fuerza bifásica para estufa o A/C."),
            SymbolInfo("OUTLET_FLOOR", "Tomacorriente de Piso", "Toma embutida en caja metálica de piso."),
            SymbolInfo("OUTLET_EXTERIOR", "Tomacorriente Exterior (WP)", "Toma con cubierta a prueba de agua (Weatherproof)."),
            SymbolInfo("OUTLET_KITCHEN", "Toma de Cocina", "Toma dedicada de 20A para electrodomésticos."),
            SymbolInfo("OUTLET_LAUNDRY", "Toma de Lavandería", "Toma de 20A para lavadora/secadora."),
            SymbolInfo("OUTLET_AC", "Toma Aire Acondicionado", "Toma dedicada con interruptor termomagnético."),
            SymbolInfo("OUTLET_REFRIGERATOR", "Toma Refrigeradora", "Toma dedicada de fuerza continua."),
            SymbolInfo("OUTLET_OVEN", "Toma de Horno", "Toma dedicada de alta corriente.")
        ),
        "DISPOSITIVOS_ESPECIALES" to listOf(
            SymbolInfo("BELL", "Timbre / Zumbador", "Campanilla de aviso acústico residencial."),
            SymbolInfo("MOTION_SENSOR", "Sensor de Movimiento (PIR)", "Detector infrarrojo de ocupación."),
            SymbolInfo("PHOTOCELL", "Fotocelda", "Relé fotoeléctrico para encendido crepuscular."),
            SymbolInfo("TIMER", "Temporizador", "Interruptor horario o temporizado analógico."),
            SymbolInfo("SMOKE_DETECTOR", "Detector de Humo", "Alarma fotoeléctrica autónoma de techo."),
            SymbolInfo("GAS_DETECTOR", "Detector de Gas", "Alarma de detección de fugas GLP/Metano.")
        ),
        "CANALIZACION" to listOf(
            SymbolInfo("BOX_RECT", "Caja Rectangular 2x4", "Caja de paso/unión para tomas e interruptores."),
            SymbolInfo("BOX_SQ", "Caja Cuadrada 4x4", "Caja metálica/PVC de distribución."),
            SymbolInfo("BOX_OCT", "Caja Octagonal 4x4", "Caja de techo para salida de iluminación."),
            SymbolInfo("BOX_REG", "Caja de Registro", "Junto a tablero o caja de paso principal."),
            SymbolInfo("CONDUIT_UP", "Subida de Tubería", "Tubo conduit subiendo a losa/piso superior."),
            SymbolInfo("CONDUIT_DOWN", "Bajada de Tubería", "Tubo conduit bajando a sótano/muro."),
            SymbolInfo("CONDUIT_CROSS", "Cruce de Tuberías", "Detalle de salto de cañería sin conexión.")
        ),
        "DISTRIBUCION" to listOf(
            SymbolInfo("METER", "Medidor de Energía", "Contador de kWh de la empresa distribuidora."),
            SymbolInfo("SERVICE_ENTRANCE", "Punto de Acometida", "Entrada de alimentación eléctrica aérea/subterránea."),
            SymbolInfo("MAIN_PANEL", "Tablero de Distribución Principal", "Caja de breakers principal (QO) de la vivienda."),
            SymbolInfo("SUB_PANEL", "Subtablero General", "Tablero de distribución secundario para cargas de apoyo.")
        )
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Biblioteca de Símbolos CAD") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBackIosNew, contentDescription = "Atrás")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Search field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Buscar símbolo eléctrico...") },
                placeholder = { Text("Lámpara, GFCI, Breaker...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(12.dp)
            )

            // Category Tab Row
            ScrollableTabRow(
                selectedTabIndex = categories.indexOfFirst { it.first == selectedCategory }.coerceAtLeast(0),
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                categories.forEach { (key, label) ->
                    Tab(
                        selected = selectedCategory == key,
                        onClick = { selectedCategory = key },
                        text = { Text(label, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Display grid of symbols matching category and query
            val activeList = (symbolsMap[selectedCategory] ?: emptyList()).filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                        it.desc.contains(searchQuery, ignoreCase = true)
            }

            if (activeList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No se encontraron símbolos que coincidan con la búsqueda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(activeList, key = { it.type }) { symbol ->
                        SymbolGridItem(symbol = symbol)
                    }
                }
            }
        }
    }
}

@Composable
fun SymbolGridItem(symbol: SymbolInfo) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                RoundedCornerShape(12.dp)
            )
            .testTag("symbol_card_${symbol.type}"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live rendering canvas
            val drawColor = MaterialTheme.colorScheme.primary
            Canvas(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.background)
                    .border(1.dp, MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            ) {
                // Draw dynamic technical blueprint dot grid
                val step = 10.dp.toPx()
                var x = 0f
                while (x <= 80.dp.toPx()) {
                    var y = 0f
                    while (y <= 80.dp.toPx()) {
                        drawCircle(
                            color = Color(0x22D0BCFF),
                            radius = 1f,
                            center = Offset(x, y)
                        )
                        y += step
                    }
                    x += step
                }

                // Render vector symbol
                CadSymbolDrawer.drawSymbol(
                    drawScope = this,
                    symbolType = symbol.type,
                    center = Offset(40.dp.toPx(), 40.dp.toPx()),
                    size = 40.dp.toPx(),
                    rotation = 0f,
                    color = drawColor
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = symbol.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = symbol.desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

data class SymbolInfo(
    val type: String,
    val name: String,
    val desc: String
)
