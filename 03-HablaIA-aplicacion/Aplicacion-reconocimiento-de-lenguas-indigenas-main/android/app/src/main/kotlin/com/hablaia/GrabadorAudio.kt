package com.hablaia

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.sqrt

class GrabadorAudio(
    private val context: Context,
    // Se llama con (número de bloque, ruta del WAV del fragmento) cada vez que se completa un segmento.
    private val onSegmento: (Int, String) -> Unit,
    private val onAmplitude: (Float) -> Unit,
) {

    companion object {
        // Frecuencia con la que se entrenó el modelo, así el audio le llega sin conversión
        private const val FRECUENCIA_PREFERIDA = 16000

        // La única frecuencia que Android garantiza en todos los teléfonos, se usa si la preferida no funciona
        // y en ese caso el audio se convierte a 16 000 Hz más adelante, antes de llegar al modelo
        private const val FRECUENCIA_RESPALDO = 44100
    }

    private val SEGMENT_SEC = 5

    private val CHANNEL = AudioFormat.CHANNEL_IN_MONO
    private val ENCODING = AudioFormat.ENCODING_PCM_16BIT

    private var grabar: AudioRecord? = null
    @Volatile
    private var grabando = false
    private var hiloGrabacion: Thread? = null
    private var procesador: ExecutorService? = null

    // Se crea al empezar cada grabación con la frecuencia que aceptó el micrófono
    private var manejadorArchivos: ManejadorArchivos? = null

    private val WAVEFORM_INTERVAL_MS = 50L

    fun startRecording(): String {

        if (grabando) return ""

        val (grabadora, sampleRate, bufferSize) = crearAudioRecord()
            ?: throw IllegalStateException("No se pudo iniciar el micrófono ni a $FRECUENCIA_PREFERIDA ni a $FRECUENCIA_RESPALDO Hz")

        Log.i("GrabadorAudio", "Grabando a $sampleRate Hz")

        val muestrasSegmento = sampleRate * SEGMENT_SEC
        val manejador = ManejadorArchivos(context, sampleRate)
        manejadorArchivos = manejador

        grabando = true

        val rutaSesion = manejador.iniciarNuevaSesion()

        procesador = Executors.newSingleThreadExecutor()

        grabar = grabadora

        grabadora.startRecording()

        hiloGrabacion = Thread {

            val segmentBuffer = ShortArray(muestrasSegmento)
            var samplesAcumulados = 0
            var bloqueContador = 0

            val readBuffer = ShortArray(bufferSize)

            var ultimoEnvioWaveform = 0L

            while (grabando) {

                val read = grabar?.read(readBuffer, 0, bufferSize) ?: 0

                if (read > 0) {

                    val tiempoActual = System.currentTimeMillis()

                    if (tiempoActual - ultimoEnvioWaveform >= WAVEFORM_INTERVAL_MS) {
                        onAmplitude(calcularAmplitud(readBuffer, read))
                        ultimoEnvioWaveform = tiempoActual
                    }

                    var offset = 0

                    while (offset < read) {

                        val espacio = muestrasSegmento - samplesAcumulados
                        val toCopy = minOf(read - offset, espacio)

                        System.arraycopy(
                            readBuffer,
                            offset,
                            segmentBuffer,
                            samplesAcumulados,
                            toCopy
                        )

                        samplesAcumulados += toCopy
                        offset += toCopy

                        if (samplesAcumulados >= muestrasSegmento) {

                            bloqueContador++

                            val copiaSegmento = segmentBuffer.copyOf()
                            val numBloque = bloqueContador

                            procesador?.execute {
                                procesarSegmento(copiaSegmento, numBloque, manejador)
                            }

                            samplesAcumulados = 0
                        }
                    }
                }
            }
        }

        hiloGrabacion?.start()

        return rutaSesion
    }

    // Prueba primero la frecuencia preferida y después la de respaldo, y devuelve el AudioRecord listo
    // junto con la frecuencia y el tamaño de búfer con que se creó, o null si ninguna funcionó
    private fun crearAudioRecord(): Triple<AudioRecord, Int, Int>? {
        for (frecuencia in intArrayOf(FRECUENCIA_PREFERIDA, FRECUENCIA_RESPALDO)) {
            val minimo = AudioRecord.getMinBufferSize(frecuencia, CHANNEL, ENCODING)
            if (minimo <= 0) continue

            val grabadora = try {
                AudioRecord(MediaRecorder.AudioSource.MIC, frecuencia, CHANNEL, ENCODING, minimo * 4)
            } catch (e: Exception) {
                Log.w("GrabadorAudio", "El micrófono no acepta $frecuencia Hz: ${e.message}")
                continue
            }

            if (grabadora.state == AudioRecord.STATE_INITIALIZED) {
                return Triple(grabadora, frecuencia, minimo)
            }
            grabadora.release()
        }
        return null
    }

    private fun procesarSegmento(segmento: ShortArray, numBloque: Int, manejador: ManejadorArchivos) {

        try {

            val normalizedBuffer = normalizeAudio(segmento)

            // El preprocesamiento (espectrograma, audio crudo, etc.) depende del modelo
            // activo y se hace después desde Flutter a partir de este WAV.
            val archivo = manejador.guardarFragmentoAudioWav(normalizedBuffer, numBloque)
                ?: return

            onSegmento(numBloque, archivo.absolutePath)

        } catch (e: Exception) {

            Log.e("GrabadorAudio", "Error procesando bloque $numBloque: ${e.message}")
        }
    }

    private fun calcularAmplitud(samples: ShortArray, cantidad: Int): Float {

        if (cantidad <= 0) return 0f

        var sumaCuadrados = 0.0

        for (i in 0 until cantidad) {
            val sample = samples[i].toDouble()
            sumaCuadrados += sample * sample
        }

        val rms = sqrt(sumaCuadrados / cantidad)

        return (rms / 32768.0).coerceIn(0.0, 1.0).toFloat()
    }

    private fun normalizeAudio(samples: ShortArray): ShortArray {

        var maxAmp = 1

        for (s in samples) {
            val absVal = abs(s.toInt())
            if (absVal > maxAmp) maxAmp = absVal
        }

        val scale = 32767f / maxAmp.toFloat()

        return ShortArray(samples.size) {
            (samples[it] * scale)
                .toInt()
                .coerceIn(-32768, 32767)
                .toShort()
        }
    }

    fun stopRecording(): String? {

        grabando = false

        try {
            hiloGrabacion?.join(1000)
        } catch (e: InterruptedException) {
            Log.e("GrabadorAudio", "Interrumpido esperando el hilo: ${e.message}")
        }

        hiloGrabacion = null

        try {
            grabar?.stop()
            grabar?.release()
        } catch (e: Exception) {
            Log.e("GrabadorAudio", "Error al detener: ${e.message}")
        }

        grabar = null

        try {
            procesador?.shutdown()
            procesador?.awaitTermination(10, TimeUnit.SECONDS)
        } catch (e: InterruptedException) {
            Log.e("GrabadorAudio", "Interrumpido esperando el procesamiento: ${e.message}")
        }

        procesador = null

        return manejadorArchivos?.unirFragmentosEnAudioCompleto()?.absolutePath
    }
}
