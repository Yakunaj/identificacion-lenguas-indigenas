# Modelos de clasificación de Habla IA

## Qué es

Es la explicación de cómo la app usa los modelos que reconocen el idioma, de dónde saca la lista de modelos disponibles y de qué forma se describe cada uno, para que se puedan agregar modelos nuevos aunque reciban otro tipo de entrada, distingan más idiomas o entreguen su resultado de otra manera, sin tener que cambiar el código de la app.

## Qué hace

Mientras se graba, la app guarda cada cinco segundos un fragmento de audio en WAV y se lo pasa al modelo activo, que según su configuración lo convierte en la entrada que espera, ya sea la imagen de un espectrograma o el audio tal cual, lo ejecuta con TFLite y convierte su salida en una probabilidad para cada idioma, de la que sale el idioma con mayor probabilidad y su confianza. Como todo parte del WAV, al volver a analizar una grabación guardada se usa el modelo que esté activo en ese momento aunque la grabación se haya hecho con otro. El usuario elige el modelo en la pestaña Ajustes de la barra inferior, en la sección Depuración, que se desactiva mientras se graba, y la app recuerda la elección para la próxima vez.

## Cómo se usa

Para agregar un modelo se copia su `.tflite` a `lib/modelos/`, que ya está declarada en `pubspec.yaml`, y se agrega su `ConfiguracionModelo` a la lista `modelosDisponibles` de `lib/estructuras/modelos_disponibles_estructura.dart`, después se corre `flutter test`, que revisa que el archivo exista, que ningún `id` se repita, que haya un solo modelo predeterminado y que la salida esté bien declarada. Las clases de la configuración están en `lib/estructuras/modelo_configuracion_estructura.dart` y las siguientes secciones explican cada una.

## La configuración del modelo, `ConfiguracionModelo`

### Qué hace

Reúne todo lo que la app necesita saber de un modelo, su identificador, que se guarda como la preferencia del usuario y no se debe repetir, el nombre que aparece al elegirlo, la versión, que se guarda junto a cada resultado como `id@version`, la ruta del archivo `.tflite`, si es el modelo que se usa cuando el usuario todavía no ha elegido ninguno, y la descripción de su entrada y de su salida.

### Cómo se usa

Se escribe una entrada nueva dentro de la lista `modelosDisponibles` con estos datos, poniendo en `archivo` la ruta completa del asset y en `entrada` y `salida` los constructores que se explican abajo, y solo un modelo de la lista debe llevar `predeterminado: true`.

```dart
ConfiguracionModelo(
  id: 'mi_modelo',
  nombre: 'Texto que ve el usuario',
  version: '1.0',
  archivo: 'lib/modelos/mi_modelo.tflite',
  predeterminado: false,
  entrada: ConfiguracionEntrada.espectrograma(),
  salida: ConfiguracionSalida.binaria(etiquetas: ['español', 'maya']),
),
```

## El modelo que ya trae la app, `mobilenetv3_es_maya`

### Qué hace

Es el único modelo declarado hoy y sirve de ejemplo completo de una ficha, usa el archivo `lib/modelos/MobileNetV3Large_normal.tflite`, recibe la imagen de un espectrograma Mel a color y devuelve un solo valor, que es la probabilidad de que el fragmento sea maya, de modo que la probabilidad de español es uno menos ese valor y gana el idioma con la probabilidad más alta.

### Cómo se usa

Así está declarado en `lib/estructuras/modelos_disponibles_estructura.dart`, con todos los parámetros escritos aunque son los valores por defecto, por lo que la entrada daría lo mismo escrita solo como `ConfiguracionEntrada.espectrograma()`, y el tamaño de la imagen, 224 por 224 con tres canales, no aparece porque la app lo lee del propio modelo al cargarlo.

```dart
const List<ConfiguracionModelo> modelosDisponibles = [
  ConfiguracionModelo(
    id: 'mobilenetv3_es_maya',
    nombre: 'MobileNetV3 · Español / Maya',
    version: '1.0',
    archivo: 'lib/modelos/MobileNetV3Large_normal.tflite',
    predeterminado: true,
    entrada: ConfiguracionEntrada.espectrograma(
      normalizacion: Normalizacion.ceroUno,
      espectrograma: ParametrosEspectrograma(
        sampleRate: 16000,
        nFft: 2048,
        hopLength: 512,
        nMels: 128,
        fMin: 0,
        fMax: 8000,
        dbMin: -80,
        mapaColor: MapaColor.inferno,
      ),
    ),
    salida: ConfiguracionSalida.binaria(etiquetas: ['español', 'maya']),
  ),
];
```

Para agregar un segundo modelo se escribe otra ficha dentro de la misma lista, con su propio `id` y `predeterminado: false`, y desde ese momento aparece en la pestaña Ajustes para elegirlo.

## La entrada de espectrograma, `ConfiguracionEntrada.espectrograma`

### Qué hace

Convierte el fragmento de audio en la imagen de un espectrograma Mel, que genera el código nativo de Kotlin con los parámetros del modelo, y la pasa al modelo como una imagen de forma `[1, alto, ancho, canales]` o `[1, canales, alto, ancho]`. El ancho, el alto y los canales se leen del propio modelo, con un canal la imagen va en gris y con tres en color. Los parámetros que no se indiquen toman los valores del modelo MobileNetV3 original, que son 16 000 Hz, una FFT de 2048 con saltos de 512, 128 bandas Mel entre 0 y 8000 Hz, un piso de −80 dB y la paleta inferno, y `nFft` siempre tiene que ser potencia de 2.

### Cómo se usa

Se indica cómo se escalan los pixeles con `normalizacion`, que puede ser `Normalizacion.ceroUno` para dividirlos entre 255, que es la opción por defecto, `Normalizacion.menosUnoUno` para llevarlos entre −1 y 1, o `Normalizacion.ninguna` para dejarlos entre 0 y 255, y si el modelo se entrenó con otro espectrograma se cambian solo los valores distintos dentro de `ParametrosEspectrograma`, con `MapaColor.gris` si se entrenó en escala de grises. Esto solo funciona si las imágenes del entrenamiento salieron del mismo generador que usa la app, el de Kotlin en `Entrenamiento/espectograma` o su versión en Python de la guía, porque un espectrograma hecho con otra herramienta, aunque tenga los mismos valores, puede pasar a decibeles, escalar o acomodar la imagen de otra forma, y entonces el modelo carga sin error pero se equivoca más.

```dart
entrada: ConfiguracionEntrada.espectrograma(
  normalizacion: Normalizacion.ceroUno,
  espectrograma: ParametrosEspectrograma(
    nMels: 64,
    mapaColor: MapaColor.gris,
  ),
),
```

## La entrada de audio crudo, `ConfiguracionEntrada.audio`

### Qué hace

Pasa al modelo el sonido tal cual, sin convertirlo en imagen, en un tensor de forma `[1, muestras]`, `[muestras]` o `[1, muestras, 1]`. Primero cambia la frecuencia de muestreo del fragmento de cinco segundos a la que pide el modelo, después lo parte en ventanas del tamaño de su entrada, rellenando con ceros la última, o descartándola si mide menos de la mitad y ya hay otras ventanas, clasifica cada ventana y promedia las probabilidades de todas.

### Cómo se usa

Se indica la frecuencia que espera el modelo en `sampleRate` y el tamaño de cada ventana en `muestras`, que se puede omitir si el modelo tiene un tamaño fijo pero hace falta cuando su entrada es dinámica, y en `normalizacion` se usa `Normalizacion.menosUnoUno` para valores entre −1 y 1, que es la opción por defecto, `Normalizacion.ceroUno` para valores entre 0 y 1, o `Normalizacion.ninguna` para pasar los enteros de 16 bits.

```dart
entrada: ConfiguracionEntrada.audio(
  sampleRate: 16000,
  muestras: 16000,
  normalizacion: Normalizacion.menosUnoUno,
),
```

## La salida del modelo, `ConfiguracionSalida`

### Qué hace

Convierte lo que entrega el modelo en una probabilidad para cada idioma. La salida binaria sirve para modelos de dos idiomas que terminan en una sola neurona sigmoide, cuyo valor es la probabilidad del segundo idioma de la lista, aunque también acepta dos valores si el modelo termina en softmax, y la salida multiclase sirve para cualquier número de idiomas, con un valor para cada uno. Si el modelo entrega valores sin la sigmoide o la softmax final, con `logits: true` la app los aplica por su cuenta. Funciona con modelos en `float32` y también con modelos cuantizados en `uint8` o `int8`.

### Cómo se usa

Se elige `ConfiguracionSalida.binaria` o `ConfiguracionSalida.multiclase` y se ponen las etiquetas en el mismo orden que se usó al entrenar, que con `image_dataset_from_directory` de Keras es el orden alfabético de las carpetas, porque el `.tflite` no guarda los nombres de los idiomas y con el orden equivocado la app funcionaría sin errores pero con los idiomas intercambiados. Si la configuración no coincide con el modelo, por ejemplo con tres etiquetas para un modelo de dos salidas, la app muestra un aviso claro al seleccionarlo.

```dart
salida: ConfiguracionSalida.multiclase(
  etiquetas: ['español', 'maya', 'náhuatl'],
  logits: false,
),
```

## Un tipo de entrada nuevo

### Qué hace

Permite que la app acepte modelos con una entrada distinta a las dos que ya existen, por ejemplo coeficientes MFCC, sin cambiar el resto del proceso, porque la app solo le pide a cada tipo de entrada que convierta el fragmento WAV de cinco segundos en los números que necesita el modelo, y todo lo demás, cargar el modelo, ejecutarlo, leer su salida y guardar el resultado, sigue igual.

### Cómo se usa

Son cuatro pasos, registrar el tipo con su constructor, escribir la clase que hace la conversión, conectarla en el `switch` que elige la clase de cada tipo y comprobar que calcula lo mismo que el entrenamiento, y si el cálculo es pesado se hace en Kotlin como los espectrogramas. Las siguientes secciones explican cada paso con el código que ya tiene la app como modelo, usando MFCC como ejemplo.

### El tipo y su constructor, `TipoEntrada` y `ConfiguracionEntrada`

#### Qué hace

`TipoEntrada` es la lista de tipos que la app conoce y `ConfiguracionEntrada` guarda los datos de cualquiera de ellos, con un constructor por tipo. Como todos sus campos son `final` y los constructores son `const`, cada constructor tiene que darle un valor a todos los campos, también a los que no usa, y por eso el de audio crudo llena `espectrograma` con los valores por defecto y el de espectrograma llena `sampleRate` y `muestras`.

```dart
// Así están hoy en lib/estructuras/modelo_configuracion_estructura.dart
const ConfiguracionEntrada.espectrograma({
  this.normalizacion = Normalizacion.ceroUno,
  this.espectrograma = const ParametrosEspectrograma(),
}) : tipo = TipoEntrada.espectrograma,
     sampleRate = 16000,
     muestras = null;

const ConfiguracionEntrada.audio({
  this.sampleRate = 16000,
  this.muestras,
  this.normalizacion = Normalizacion.menosUnoUno,
}) : tipo = TipoEntrada.audio,
     espectrograma = const ParametrosEspectrograma();
```

#### Cómo se usa

Se agrega el valor al enum, se crea una clase con los parámetros del tipo nuevo, igual que `ParametrosEspectrograma`, se agrega su campo a `ConfiguracionEntrada` con su constructor, y se le da un valor a ese campo nuevo en los dos constructores que ya existen, porque si falta en alguno Dart no compila.

```dart
enum TipoEntrada { espectrograma, audio, mfcc }

/// Parámetros con los que se entrenó el modelo.
class ParametrosMfcc {
  final int sampleRate;
  final int nMfcc;
  final int nFft;
  final int hopLength;

  const ParametrosMfcc({
    this.sampleRate = 16000,
    this.nMfcc = 40,
    this.nFft = 512,
    this.hopLength = 160,
  });
}

// Dentro de ConfiguracionEntrada:
final ParametrosMfcc mfcc;

const ConfiguracionEntrada.mfcc({
  this.mfcc = const ParametrosMfcc(),
  this.normalizacion = Normalizacion.ninguna,
}) : tipo = TipoEntrada.mfcc,
     espectrograma = const ParametrosEspectrograma(),
     sampleRate = 16000,
     muestras = null;

// Y en .espectrograma y .audio se agrega al final de su lista de inicialización:
//   mfcc = const ParametrosMfcc()
```

### La conversión, `EntradaModelo`

#### Qué hace

Cada tipo de entrada es una clase que implementa `EntradaModelo` en `lib/servicios/modelo/entradas_modelo.dart`, en su constructor lee del modelo el tamaño que espera y en su método `preparar` recibe el fragmento y devuelve una lista de entradas, una por ventana, que la app clasifica una por una para después promediar sus probabilidades, aunque la mayoría de los modelos devuelve una sola. La app ya trae lo necesario para no empezar de cero, `leerPcm` lee el WAV, `remuestrear` lo lleva a la frecuencia que se pida con valores entre −1 y 1, y `codificarEntrada` convierte una lista de flotantes al formato del tensor, sea `float32` o cuantizado en `uint8` o `int8`.

```dart
// Así prepara hoy el audio crudo la clase EntradaAudio (resumida)
class EntradaAudio implements EntradaModelo {
  final ConfiguracionEntrada configuracion;
  final Interpreter interprete;
  late final int muestrasVentana;

  EntradaAudio(this.configuracion, this.interprete) {
    final tensor = interprete.getInputTensor(0);
    validarTipoTensor(tensor, 'entrada');
    muestrasVentana = numeroElementos(tensor.shape);
  }

  @override
  Future<List<ByteBuffer>> preparar(SegmentoAudio segmento) async {
    final pcm = await segmento.leerPcm();
    final audio = pcm.remuestrear(configuracion.sampleRate);
    final tensor = interprete.getInputTensor(0);

    final ventanas = <ByteBuffer>[];
    for (int inicio = 0; inicio < audio.length; inicio += muestrasVentana) {
      final ventana = Float32List(muestrasVentana);
      // ... copia las muestras de esta ventana, ya normalizadas
      ventanas.add(codificarEntrada(ventana, tensor));
    }
    return ventanas;
  }
}
```

#### Cómo se usa

La clase nueva sigue la misma forma, y lo único que cambia es el cálculo dentro de `preparar`, que debe devolver exactamente tantos números como elementos tiene el tensor del modelo y en el mismo orden con el que se entrenó.

```dart
class EntradaMfcc implements EntradaModelo {
  final ConfiguracionEntrada configuracion;
  final Interpreter interprete;

  EntradaMfcc(this.configuracion, this.interprete) {
    validarTipoTensor(interprete.getInputTensor(0), 'entrada');
  }

  @override
  Future<List<ByteBuffer>> preparar(SegmentoAudio segmento) async {
    final p = configuracion.mfcc;
    final audio = (await segmento.leerPcm()).remuestrear(p.sampleRate);
    final valores = calcularMfcc(audio, p); // el cálculo nuevo, Float32List
    return [codificarEntrada(valores, interprete.getInputTensor(0))];
  }
}
```

### La conexión, `EntradaModelo.crear`

#### Qué hace

Es el `switch` que elige la clase de cada tipo cuando se carga un modelo, y como cubre todos los valores de `TipoEntrada` sin un caso por defecto, Dart da error al compilar si se agrega un tipo y no se agrega su caso, así que no se puede olvidar.

```dart
// Así está hoy en lib/servicios/modelo/entradas_modelo.dart
static EntradaModelo crear(
  ConfiguracionEntrada configuracion,
  Interpreter interprete,
) {
  switch (configuracion.tipo) {
    case TipoEntrada.espectrograma:
      return EntradaEspectrograma(configuracion, interprete);
    case TipoEntrada.audio:
      return EntradaAudio(configuracion, interprete);
  }
}
```

#### Cómo se usa

Se agrega un caso para el tipo nuevo, y desde ese momento cualquier ficha que use `ConfiguracionEntrada.mfcc(...)` funciona en la app.

```dart
    case TipoEntrada.mfcc:
      return EntradaMfcc(configuracion, interprete);
```

### El cálculo en Kotlin, para conversiones pesadas

#### Qué hace

Si el cálculo es pesado conviene hacerlo en Kotlin, que es como funcionan los espectrogramas, Flutter le manda a Kotlin la ruta del WAV y los parámetros por el canal `com.hablaia/language`, y Kotlin lee el archivo, hace el cálculo en un hilo aparte para no congelar la pantalla y devuelve el resultado.

```dart
// Así pide hoy Flutter el espectrograma, en EntradaEspectrograma.preparar
final respuesta = await _canal.invokeMapMethod<String, dynamic>(
  'espectrograma',
  {
    'ruta': segmento.rutaWav,
    'parametros': configuracion.espectrograma.aMapa(
      ancho: ancho,
      alto: alto,
    ),
  },
);
```

```kotlin
// Y así lo atiende hoy MainActivity.kt (resumido)
"espectrograma" -> {
    val ruta = call.argument<String>("ruta")
    val parametrosMapa = call.argument<Map<String, Any>>("parametros")

    preprocesador.execute {
        try {
            val parametros = ParametrosEspectrograma.desdeMapa(parametrosMapa)
            val (muestras, sampleRate) = ManejadorArchivos.leerWav(File(ruta))
            val rgb = GeneradorEspectrograma.generaRgb(muestras, sampleRate, parametros)
            runOnUiThread { result.success(mapOf("rgb" to rgb)) }
        } catch (e: Exception) {
            runOnUiThread { result.error("ERR_ESPECTROGRAMA", e.message, null) }
        }
    }
}
```

#### Cómo se usa

Se agrega otro caso con el mismo patrón al `when (call.method)` de `MainActivity.kt`, por ejemplo `"mfcc"`, con su propia clase de Kotlin para el cálculo, y desde `preparar` se llama con `_canal.invokeMapMethod('mfcc', {...})`. Cualquier cambio en Kotlin obliga a detener la app y volver a ejecutar `flutter run`, porque la recarga en caliente no aplica al código nativo.

### Comprobar que coincide con el entrenamiento

#### Qué hace

Es la parte que más falla, porque si la app calcula la entrada aunque sea un poco distinto que el entrenamiento, con otros parámetros, otro escalado u otro orden de los números, el modelo carga sin ningún error pero se equivoca más, así que conviene pasar un mismo WAV por el código de Python del entrenamiento y por la app y comparar algunos valores.

#### Cómo se usa

Las pruebas de `test/modelos_test.dart` ya traen la función `wav()`, que arma un WAV en memoria igual al que escribe Kotlin, y sirven de plantilla para probar el cálculo nuevo contra valores sacados de Python.

```dart
// Así está hoy una de las pruebas de AudioPcm en test/modelos_test.dart
test('un fragmento grabado a 16 kHz llega al modelo sin conversión', () {
  final muestras = [for (int i = 0; i < 80000; i++) (i % 200) - 100];
  final pcm = AudioPcm.desdeWav(wav(muestras, sampleRate: 16000));
  expect(pcm.sampleRate, 16000);
  final r = pcm.remuestrear(16000);
  expect(r.length, 80000);
  for (final i in [0, 1, 150, 79999]) {
    expect(r[i], muestras[i] / 32768.0);
  }
});
```

Al terminar se declara el modelo como cualquier otro, con `entrada: ConfiguracionEntrada.mfcc(mfcc: ParametrosMfcc(nMfcc: 40))`, y se agrega a este documento una sección que explique el tipo nuevo.

## Lo que la app todavía no cubre

### Qué hace

Son los casos que no se resuelven con una ficha ni con un tipo de entrada nuevo, porque dependen de partes de la app que hoy tienen un valor fijo, y conviene conocerlos antes de entrenar un modelo para no encontrarlos al final.

### Cómo se usa

Si un modelo nuevo cae en alguno de estos casos hay que cambiar el archivo que se indica, y después volver a correr `flutter test`.

- La duración del fragmento es de cinco segundos para todos los modelos y está en `GrabadorAudio.kt`, así que un modelo entrenado con otra duración necesita cambiar ese valor, y entonces cambia para todos.

```kotlin
private val SEGMENT_SEC = 5
```

- La app usa solo la primera entrada y la primera salida del modelo, así que un modelo con varias entradas o varias salidas necesita cambiar `_ModeloCargado.clasificar` en `lib/servicios/modelo_servicio.dart`, por ejemplo con `runForMultipleInputs` de TFLite.

```dart
for (final datos in entradas) {
  final buffer = salida.crearBuffer();
  interprete.run(datos, buffer); // una entrada, una salida
  // ...
}
```

- Solo se aceptan tensores `float32`, `uint8` e `int8`, y otro tipo, como `float16` en la entrada, necesita agregarse en `lib/servicios/modelo/tensores.dart`, en la lista y en `codificarEntrada` y `decodificarSalida`.

```dart
const _tiposSoportados = {TensorType.float32, TensorType.uint8, TensorType.int8};
```

- Una salida que no sea una probabilidad por idioma, por ejemplo un número o varias cabezas, se agrega igual que una entrada nueva, con un valor en `TipoSalida`, su constructor en `ConfiguracionSalida` y su manejo en `SalidaModelo`, en `lib/servicios/modelo/salidas_modelo.dart`.
- Un espectrograma con otra paleta que no sea inferno o gris, otra forma de pasar a decibeles o la imagen en otra orientación necesita cambiar `GeneradorEspectrograma.kt` y el generador del entrenamiento por igual.
