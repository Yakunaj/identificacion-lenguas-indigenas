# Extras

## Qué es

Es la carpeta con los archivos y enlaces de apoyo para seguir desarrollando la aplicación Habla IA, el material que no forma parte del código de la app ni del entrenamiento pero que sirve de referencia para quien continúe el proyecto.

## Qué hace

Reúne en un solo lugar lo que hace falta consultar durante el desarrollo, como documentos, diagramas o enlaces a la documentación y a los recursos que se usaron, para que no haya que buscarlos cada vez que se retoma el trabajo. Por ahora tiene `Ejemplo_rapido_Flutter.md`, una introducción a Flutter con un ejemplo que imita la pantalla principal de la app, la explicación de cómo se lee su notación, cómo funcionan los widgets y cómo se comunica Flutter con Kotlin. También tiene los cuatro diagramas del programa que aparecen en el manual técnico, `diagrama_1_arquitectura.png` con las dos capas de la app y los canales entre ellas, `diagrama_2_grabacion.png` con la secuencia de una grabación desde que se presiona el botón hasta que se guarda en SQLite, `diagrama_3_procesamiento.png` con el camino de un fragmento de audio hasta el idioma y su confianza, y `diagrama_4_declaracion_modelo.png` con para qué usa la app cada campo de la ficha de un modelo, que conviene rehacer cuando cambie la app para mantenerlos al día.

## Cómo se usa

Los archivos se guardan directamente en esta carpeta y los enlaces se anotan en este README, cada uno con una frase que explique para qué sirve, teniendo en cuenta que los modelos `.keras`, los `.zip` y las grabaciones de audio no se suben al repositorio porque el `.gitignore` los deja fuera.
