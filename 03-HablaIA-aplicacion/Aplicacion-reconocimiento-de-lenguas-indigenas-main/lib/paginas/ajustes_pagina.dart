import 'package:flutter/material.dart';
import '../estructuras/modelo_configuracion_estructura.dart';
import '../servicios/modelo_servicio.dart';

// Página de ajustes, a la que se entra desde la barra inferior. Tiene la
// sección de depuración con el selector del modelo de clasificación, que
// antes era el botón ⚙ de la pantalla principal. La barra inferior desactiva
// esta pestaña mientras se graba para no cambiar de modelo a media grabación.
class AjustesPagina extends StatefulWidget {
  const AjustesPagina({super.key});

  @override
  State<AjustesPagina> createState() => _AjustesPaginaState();
}

class _AjustesPaginaState extends State<AjustesPagina> {
  final ClasificadorServicio _clasificador = ClasificadorServicio.instancia;

  /// Modelo que se está cargando después de tocarlo; mientras tanto la lista
  /// no acepta otra elección.
  String? _cargandoId;

  String? _error;

  @override
  void initState() {
    super.initState();
    _inicializar();
  }

  Future<void> _inicializar() async {
    try {
      await _clasificador.inicializar();
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = 'No se pudo cargar el modelo: $e');
    }
  }

  Future<void> _seleccionar(ConfiguracionModelo modelo) async {
    if (_cargandoId != null || modelo.id == _clasificador.modeloActivo?.id) {
      return;
    }

    setState(() {
      _cargandoId = modelo.id;
      _error = null;
    });

    try {
      await _clasificador.seleccionarModelo(modelo.id);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text('Modelo activo: ${modelo.nombre}')),
      );
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = 'No se pudo cargar el modelo: $e');
    } finally {
      if (mounted) setState(() => _cargandoId = null);
    }
  }

  String _detalle(ConfiguracionModelo modelo) =>
      '${modelo.salida.etiquetas.join(' · ')}  —  '
      'entrada: ${modelo.entrada.tipo.name}  —  v${modelo.version}';

  @override
  Widget build(BuildContext context) {
    final esquema = Theme.of(context).colorScheme;

    return Scaffold(
      appBar: AppBar(title: const Text('Ajustes')),
      body: ListenableBuilder(
        listenable: _clasificador,
        builder: (context, _) {
          final activo = _clasificador.modeloActivo;

          return ListView(
            children: [
              const _EncabezadoSeccion('Depuración'),

              const ListTile(
                leading: Icon(Icons.tune),
                title: Text('Modelo de clasificación'),
                subtitle: Text(
                  'Se usa en las grabaciones nuevas y al volver a analizar '
                  'una grabación. La app recuerda la elección.',
                ),
              ),

              for (final modelo in _clasificador.modelosDisponibles)
                ListTile(
                  key: ValueKey('modelo_${modelo.id}'),
                  enabled: _cargandoId == null,
                  selected: modelo.id == activo?.id,
                  leading: _cargandoId == modelo.id
                      ? const SizedBox(
                          width: 24,
                          height: 24,
                          child: CircularProgressIndicator(strokeWidth: 2.5),
                        )
                      : Icon(
                          modelo.id == activo?.id
                              ? Icons.radio_button_checked
                              : Icons.radio_button_unchecked,
                        ),
                  title: Text(modelo.nombre),
                  subtitle: Text(_detalle(modelo)),
                  onTap: () => _seleccionar(modelo),
                ),

              if (activo == null && _error == null)
                const ListTile(
                  leading: Icon(Icons.hourglass_empty),
                  title: Text('Cargando el modelo…'),
                ),

              if (_error != null)
                ListTile(
                  leading: Icon(Icons.error_outline, color: esquema.error),
                  title: Text(_error!, style: TextStyle(color: esquema.error)),
                ),
            ],
          );
        },
      ),
    );
  }
}

class _EncabezadoSeccion extends StatelessWidget {
  final String texto;

  const _EncabezadoSeccion(this.texto);

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 20, 16, 4),
      child: Text(
        texto.toUpperCase(),
        style: TextStyle(
          color: Theme.of(context).colorScheme.tertiary,
          fontWeight: FontWeight.bold,
          letterSpacing: 1.2,
          fontSize: 13,
        ),
      ),
    );
  }
}
