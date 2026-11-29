\# Diseño (fuente: Stitch/Figma; colores muestreados de las pantallas)

Colores: fondo Creador degradado vertical #FEFBEA → #FEF3C8 → #FDE68B. Fondo Cuentacuentos (final feliz) #FDE799 → #FFE294.

Jugar #36D16F · Dado #8249F1 · Corona #F8BA25 · Insignia estrella #EA580C · Selección (aro y check) #0284C7 · Check Terminar #34D399 · Flecha Continuar #3B82F6 · Tarjetas #FFFFFF · Texto #935D3F.

Finales: feliz = fondo cálido anterior; aventura (propuesto) = degradado azul violeta suave #C7D2FE → #E9E3FF, nunca oscuro; sorpresa (propuesto) = coral #FFD2C2 → #FFE3D6.

Forma: esquinas muy redondeadas (28 dp), borde blanco, sombra suave. Tipografía redondeada (parece Quicksand; confírmala en Figma).



\## Pantalla Creador, de arriba abajo

1\. Logo de Miss (izquierda, 48 dp, sin fondo de botón) y engranaje (derecha, círculo blanco).

2\. Bandeja del par: dos avatares redondos unidos por «+»; el primero con corona (principal), el segundo con estrella naranja (acompañante). Hueco vacío = círculo punteado con «+».

3\. Carrusel de personajes (HorizontalPager): tarjeta central grande con borde blanco; laterales más pequeñas e inclinadas ±4°, asomando. Tocar selecciona.

4\. Carrusel de lugares: tarjetas apaisadas, la central más grande; la elegida lleva check azul.

5\. Bandeja de finales: tres teselas casi cuadradas (\~96 dp) con ícono grande y rótulo pequeño: «Final feliz», «Aventura», «Sorpresa». La elegida: aro azul de 3 dp + check; las otras con íconos a color y fondo algo más claro (no apagadas).

6\. Abajo: dado morado redondo (72 dp) a la izquierda; Jugar verde redondo (96 dp) a la derecha.



\## Pantalla Cuentacuentos

1\. Flecha de volver (círculo blanco) y, a la derecha, el ícono del final elegido en un círculo blanco.

2\. Marco cuadrado (\~88 % del ancho, esquinas 28 dp, borde blanco 8 dp, sombra) con la imagen compuesta.

3\. Tres puntos de avance (el primero activo, #F59E0B).

4\. Avatar de Miss (círculo blanco, 40 dp) + onda de voz (degradado rosa → lila → azul, \~80 % del ancho).

5\. Dos tarjetas blancas cuadradas: «Terminar historia» (ícono check verde) y «Continuar la aventura» (huellas con flecha), ambas activas.



\## Composición (lienzo cuadrado)

\- Escenario a lienzo completo. Personaje: alto = 40 % del lienzo × scale del canon.json; pies en y = 88 %.

\- Principal a la izquierda (centro x = 28 %); acompañante a la derecha (x = 72 %) reflejado horizontalmente, de modo que se miren.

\- Sombra de contacto: elipse blanda marrón oscuro, alfa 35 %, 66 % del ancho del personaje, en los pies.

\- Orden: escenario, sombras, principal, acompañante.

