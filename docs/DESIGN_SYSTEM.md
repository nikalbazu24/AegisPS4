# AegisPS4 — Guía de diseño (para la IA que programa)

AegisPS4 es un emulador de PS4 para Android. Este documento describe el diseño que hay que construir: horizontal primero y manejable con mando o con el dedo. El equipo de prueba principal es una AYN Thor, que tiene dos pantallas.

## 1. Identidad
- **Ícono:** las letras "A4" en blanco que brillan, sobre un fondo índigo profundo, atravesadas en diagonal por un corte de luz cian. El ícono existente se usa tal cual; no se redibuja.
- **Firma visual: "el corte".** Es una barra delgada de luz cian inclinada a 50°, la misma diagonal del ícono. Se repite en toda la app:
  - Indicador de selección (junto al elemento activo de un menú o lista).
  - Nivel de compatibilidad: 5 cortes, encendidos según el nivel.
  - Barras de rendimiento hechas de segmentos con forma de corte.
  - Indicador de carga: 5 cortes que laten en secuencia.
  - Arranque: un corte de luz barre la pantalla antes de que aparezca el ícono.
- **Acción principal:** botón blanco brillante (como las letras del ícono) con texto marino. Hay uno solo por pantalla.
- El cian marca lo seleccionado, el foco y lo que está en vivo.

## 2. Colores (tokens)
| Token | Hex | Uso |
|---|---|---|
| abismo | #020A2E | Fondo base |
| marino | #07114A | Paneles; tono medio del degradado |
| indigo | #1F2688 | Resplandor en una esquina del fondo |
| panel | #0E1A66 | Elemento seleccionado en listas |
| superficie | #0A1452 | Botones grandes, interruptor apagado |
| lineaSuave | #1A2470 | Divisores; segmentos apagados |
| linea | #2A3A9A | Bordes |
| blanco | #F4F7FF | Texto y botón principal |
| niebla | #B4BEE8 | Texto secundario |
| acero | #8590C8 | Rótulos y ayudas |
| corte | #7DE8FA | Firma: selección, foco, lo que está en vivo |
| corteBorde | #1D88E8 | Resplandor del corte; interruptor encendido |
| peligro | #FF9A8F | Salir, borrar (solo texto) |

**Fondo de pantalla:** degradado radial desde una esquina: indigo 0 % → marino 38 % → abismo 78 %.

**Brillo (glow):** solo en tres cosas:
- Botón blanco: sombra 0 0 26 dp blanco al 30 %.
- Títulos grandes: text-shadow 0 0 22 dp blanco al 33 %.
- Elementos cian: sombra 0 0 8–20 dp de #1D88E8 o #7DE8FA.

**Compatibilidad:**
| Nivel | Hex | Significado |
|---|---|---|
| PERFECTO (5) | #6CF0C2 | De principio a fin, sin fallos |
| JUGABLE (4) | #7DE8FA | Detalles menores |
| CON FALLOS (3) | #FFC24D | Se termina con problemas |
| SOLO ARRANCA (2) | #C9A2FF | Llega al menú, pero no se puede jugar |
| NO ARRANCA (1) | #8590C8 | No inicia o sin probar |

**Medidores:** GPU #7DE8FA · CPU #9FA9FF · Temperatura #FFC24D.

## 3. Tipografía (Google Fonts, empaquetadas en la app)
- **Rubik** 700/800: títulos y números grandes. Tiene esquinas suaves, como las letras del ícono.
- **Inter** 400/600/700: texto, botones y menús. Base de 14 sp.
- **JetBrains Mono** 400/600: datos técnicos y rótulos EN MAYÚSCULAS, 10–12 sp, interletra +14 a +18 %.
- **Logotipo de texto:** "Aegis" en blanco y "PS4" en cian (#7DE8FA), ambos en Rubik 800.

## 4. Forma
- **El corte:** rectángulo de 4–6 dp de ancho por 14–20 dp de alto, esquinas de 2 dp, inclinado con skewX(−40°), es decir, 50° respecto a la horizontal. Encendido: corte con brillo. Apagado: lineaSuave o #22306E, sin brillo.
- **Radios:** 14 dp en tarjetas, 18 dp en paneles y carátulas grandes, píldora en botones y chips.
- **Medidas:** zonas táctiles de al menos 44 dp; botón principal de 48–52 dp de alto.
- **Íconos:** trazo de 1,7 dp, sin relleno. Sin emojis.
- **Foco (mando):** contorno cian de 2 dp, separado 3 dp.
- **Carátulas sin imagen:** se genera una de reemplazo con un color de fondo oscuro y una banda de color inclinada a 50° que brilla.

## 5. Pantallas
1. **Arranque:**
   - Un corte cian cruza la pantalla en 1,4 s.
   - Aparece el ícono (180 dp, esquinas de 40 dp, con resplandor azul) creciendo de 92 % a 100 %.
   - Debajo, "AegisPS4" y la frase "Tus juegos de PS4, en la palma de tu mano.".
   - Abajo, 5 cortes que laten y el texto "COMPILANDO SOMBREADORES · 92%".
2. **Biblioteca:**
   - Barra lateral de 76 dp: ícono, Biblioteca, Instalar, Ajustes y perfil.
   - Encabezado: rótulo "BIBLIOTECA · N JUEGOS", título "Tus juegos" y chips de filtro (Todos, Perfectos, Jugables, En pruebas).
   - Juego destacado: carátula de 300 dp, 5 cortes de compatibilidad con su nombre, título grande, nota, botones "Jugar" (blanco) y "Detalles", más tamaño y última sesión.
   - Fila de carátulas de 108×120 dp. La seleccionada lleva borde cian de 2 dp, brillo y sube 4 dp.
   - Pie con datos técnicos.
3. **Detalles del juego:**
   - Columna izquierda de 330 dp con la carátula a sangre, el código, el título y las horas jugadas.
   - A la derecha: escala de compatibilidad de 5 barras inclinadas con la actual encendida, notas (OK / AVISO) y ajustes solo para ese juego (escala 0,75× / 1× / 1,5×, límite 30 / 60 / Libre).
   - Botones "Jugar" y "Partidas guardadas".
4. **En juego (pausa):**
   - El juego queda oscurecido al 80 %.
   - Izquierda: los cuadros/s en número gigante con brillo, y GPU, CPU y temperatura como barras de 20 cortes.
   - Derecha: Reanudar, Guardar estado, Cargar estado, Captura, Ajustes de este juego y, en color peligro, "Salir a la biblioteca". El elemento activo lleva fondo panel y un corte cian.
5. **Ajustes:**
   - Panel de 280 dp con las categorías: Gráficos, CPU, Sonido, Controles, Archivos, Doble pantalla.
   - En Gráficos: controlador de GPU (Sistema / Turnip), resolución interna, sincronía vertical, compilar en segundo plano, y los botones "Recompilar sombreadores" (borde cian) y "Valores recomendados".
6. **Doble pantalla (AYN Thor):**
   - Pantalla superior: solo el juego, sin nada encima.
   - Pantalla inferior: ícono y nombre del juego, tiempo de sesión, cuadros/s grande, barras de GPU/CPU/temperatura, 4 botones grandes (Guardar, Cargar, Captura, Pausa) y una línea con el último aviso.

## 6. Movimiento
- **Curva base:** cubic-bezier(.2,.7,.1,1). Nada rebota.
- **Barrido del arranque:** 1,4 s.
- **Ícono:** 1 s. **Textos:** 0,8 s, subiendo 10 dp.
- **Selección de carátula:** 200 ms.
- **Cortes de carga:** opacidad de 25 a 100 %, 1,2 s, con 150 ms de desfase entre uno y otro.

## 7. Reglas
- Una sola acción blanca brillante por pantalla.
- Todo lo inclinado va a 50°. Nunca otro ángulo.
- No usar logos ni símbolos de botones de Sony en la interfaz propia.
- Todo debe poder recorrerse con la cruceta y A/B.

El boceto interactivo de referencia está en el lienzo de diseño "AegisPS4 — Diseño de la app".
