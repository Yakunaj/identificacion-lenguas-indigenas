import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:hablaia/estructuras/modelos_disponibles_estructura.dart';
import 'package:hablaia/paginas/principal_pagina.dart';
import 'package:hablaia/servicios/grabacion_servicio.dart';
import 'package:hablaia/widgets/barra_navegacion_widget.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  setUp(() {
    SharedPreferences.setMockInitialValues({});
    Grabacion.enCurso.value = false;
  });

  testWidgets('el selector de modelo está en Ajustes, no en Principal', (
    tester,
  ) async {
    await tester.pumpWidget(const MaterialApp(home: MainNavigation()));

    expect(find.byTooltip('Elegir modelo'), findsNothing);
    expect(find.byIcon(Icons.tune), findsNothing);

    await tester.tap(find.text('Ajustes'));
    await tester.pumpAndSettle();

    expect(find.text('DEPURACIÓN'), findsOneWidget);
    expect(find.text('Modelo de clasificación'), findsOneWidget);
    for (final modelo in modelosDisponibles) {
      expect(find.text(modelo.nombre), findsOneWidget);
    }
  });

  testWidgets('la pantalla principal sigue viva al cambiar de pestaña', (
    tester,
  ) async {
    await tester.pumpWidget(const MaterialApp(home: MainNavigation()));

    State principal() => tester.state(
      find.byType(PrincipalPagina, skipOffstage: false),
    );
    final antes = principal();

    await tester.tap(find.text('Ajustes'));
    await tester.pumpAndSettle();
    expect(find.text('Modelo de clasificación'), findsOneWidget);
    // Sigue montada aunque no se vea, así que una grabación no se corta.
    expect(identical(principal(), antes), isTrue);

    await tester.tap(find.text('Principal'));
    await tester.pumpAndSettle();
    expect(identical(principal(), antes), isTrue);
    expect(find.text('Modelo de clasificación'), findsNothing);
  });

  testWidgets('Ajustes no se abre mientras se graba', (tester) async {
    await tester.pumpWidget(const MaterialApp(home: MainNavigation()));

    Grabacion.enCurso.value = true;
    await tester.pump();
    await tester.tap(find.text('Ajustes'), warnIfMissed: false);
    await tester.pumpAndSettle();
    expect(find.text('Modelo de clasificación'), findsNothing);

    Grabacion.enCurso.value = false;
    await tester.pump();
    await tester.tap(find.text('Ajustes'));
    await tester.pumpAndSettle();
    expect(find.text('Modelo de clasificación'), findsOneWidget);
  });
}
