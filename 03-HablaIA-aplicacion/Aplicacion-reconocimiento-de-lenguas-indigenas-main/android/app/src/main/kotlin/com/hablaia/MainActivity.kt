package com.hablaia

import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

// Servicio principal de la aplicación que maneja la comunicación
// entre Flutter y el código nativo de Android.
class MainActivity : FlutterActivity() {

    private val METHOD_CHANNEL = "com.hablaia/language"
    private val EVENT_CHANNEL = "com.hablaia/stream"

    private var grabar: GrabadorAudio? = null
    private var eventSink: EventChannel.EventSink? = null

    // Hilo de trabajo para preprocesamientos pesados (espectrogramas) fuera del hilo de UI.
    private val preprocesador: ExecutorService = Executors.newSingleThreadExecutor()

    // Configura el motor de Flutter y establece los canales
    // de comunicación para recibir eventos y llamadas desde Flutter.
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        /*
         * Este canal recibe eventos enviados desde GrabadorAudio
         * hacia Flutter.
         *
         */

        EventChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            EVENT_CHANNEL
        ).setStreamHandler(
            object : EventChannel.StreamHandler {

                override fun onListen(
                    arguments: Any?,
                    sink: EventChannel.EventSink?
                ) {
                    eventSink = sink
                }

                override fun onCancel(arguments: Any?) {
                    eventSink = null
                }
            }
        )

        /*
         * Recibe las instrucciones desde Flutter:
         *
         * "start"         → iniciar grabación
         * "stop"          → detener grabación
         * "espectrograma" → genera el espectrograma de un WAV con los
         *                   parámetros del modelo (devuelve pixeles RGB)
         */

        MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            METHOD_CHANNEL
        ).setMethodCallHandler { call, result ->

            when (call.method) {


                "start" -> {

                    if (grabar != null) {
                        result.success(null)
                        return@setMethodCallHandler
                    }

                    try {

                        grabar = GrabadorAudio(
                            applicationContext,



                            onSegmento = { numero, ruta ->

                                runOnUiThread {

                                    eventSink?.success(
                                        mapOf(
                                            "type" to "segmento",
                                            "numero" to numero,
                                            "ruta" to ruta
                                        )
                                    )
                                }
                            },


                            onAmplitude = { amplitud ->

                                runOnUiThread {

                                    eventSink?.success(
                                        mapOf(
                                            "type" to "amplitude",
                                            "value" to amplitud
                                        )
                                    )
                                }
                            }
                        )

                        /*
                         * Iniciar grabación
                         */

                        val sessionPath =
                            grabar?.startRecording()

                        result.success(sessionPath)

                    } catch (e: Exception) {

                        // Se descarta el grabador que falló para que el siguiente intento cree uno nuevo
                        grabar = null

                        result.error(
                            "ERR_START",
                            e.message,
                            null
                        )
                    }
                }

                "stop" -> {

    val grabadorActual = grabar
    grabar = null

    result.success(null)

    Thread {
        try {
            val rutaCompleto = grabadorActual?.stopRecording()

            runOnUiThread {
                eventSink?.success(
                    mapOf(
                        "type" to "completo",
                        "path" to rutaCompleto
                    )
                )
            }
        } catch (e: Exception) {
        }
    }.start()

}

                "espectrograma" -> {
                    val ruta = call.argument<String>("ruta")
                    val parametrosMapa = call.argument<Map<String, Any>>("parametros")

                    if (ruta == null) {
                        result.error("ERR_ARGS", "Falta el argumento 'ruta'", null)
                        return@setMethodCallHandler
                    }

                    preprocesador.execute {
                        try {
                            val parametros = ParametrosEspectrograma.desdeMapa(parametrosMapa)
                            val (muestras, sampleRate) = ManejadorArchivos.leerWav(File(ruta))
                            val rgb = GeneradorEspectrograma.generaRgb(muestras, sampleRate, parametros)

                            runOnUiThread {
                                result.success(
                                    mapOf(
                                        "ancho" to parametros.ancho,
                                        "alto" to parametros.alto,
                                        "rgb" to rgb
                                    )
                                )
                            }
                        } catch (e: Exception) {
                            runOnUiThread {
                                result.error("ERR_ESPECTROGRAMA", e.message, null)
                            }
                        }
                    }
                }

                else -> result.notImplemented()
            }
        }
    }



   override fun onDestroy() {
    val grabadorActual = grabar
    grabar = null
    Thread { grabadorActual?.stopRecording() }.start()
    preprocesador.shutdown()
    super.onDestroy()
}
}