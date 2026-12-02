import 'package:flutter/material.dart';
import '../paginas/principal_pagina.dart';
import '../paginas/audios_pagina.dart';
import '../paginas/ajustes_pagina.dart';
import '../servicios/grabacion_servicio.dart';

// Widget de navegación principal con barra de navegación inferior para cambiar entre la página principal, la de audios y la de ajustes.
class MainNavigation extends StatefulWidget {
  const MainNavigation({super.key});

  @override
  State<MainNavigation> createState() => _MainNavigationState();
}

// Estado del widget de navegación principal, que maneja la lógica de cambio de página y la barra de navegación inferior.
class _MainNavigationState extends State<MainNavigation> {
  int _indiceActual = 0;

  // Pestañas que se crean al abrirlas y se descartan al salir, en el orden de
  // la barra a partir de la segunda. La principal no está aquí porque se
  // mantiene viva siempre (ver build).
  static const List<Widget> _otrasPaginas = [AudiosPagina(), AjustesPagina()];

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: Stack(
        fit: StackFit.expand,
        children: [
          // La pantalla principal sigue viva aunque se cambie de pestaña, para
          // que una grabación en curso no se pierda: sigue grabando, se detiene
          // sola al minuto y se guarda.
          Offstage(
            offstage: _indiceActual != 0,
            child: const PrincipalPagina(),
          ),
          if (_indiceActual > 0) _otrasPaginas[_indiceActual - 1],
        ],
      ),
      // Ajustes se desactiva mientras se graba, para no cambiar de modelo a
      // media grabación.
      bottomNavigationBar: ValueListenableBuilder<bool>(
        valueListenable: Grabacion.enCurso,
        builder: (context, grabando, _) => NavigationBar(
          selectedIndex: _indiceActual,
          onDestinationSelected: (int index) {
            setState(() {
              _indiceActual = index;
            });
          },
          destinations: [
            const NavigationDestination(
              icon: Icon(Icons.home),
              label: 'Principal',
            ),
            const NavigationDestination(
              icon: Icon(Icons.music_note),
              label: 'Audios',
            ),
            NavigationDestination(
              icon: const Icon(Icons.settings),
              label: 'Ajustes',
              enabled: !grabando,
            ),
          ],
        ),
      ),
    );
  }
}
