# FreeLLMAPI — Inventario píxel de clonación: 108 imágenes futuristas reales v1.5.0

Fuente: `imagenes-futuristas-reales-v1.5.0/*.webp` (108) + `INDICE.md` (mapeo pantalla).
Medido el 2026-12-19 con Python/PIL+numpy muestreando píxeles; sin editar código de la app.
Inspección visual directa de representantes: 001 Inicio, 002 Modelos, 003 Chat, 005 Más,
017 Auditoría, 018 Terminal, 082 Termux y 100 diálogo Descargar distribución.

## Método (reproducible, honesto)

Las imágenes son generadas: no hay colores planos, hay degradados, nebulosa de fondo y glow.
Cada HEX de la tabla es un **representante medido**, no un token que la imagen «declare»:

- **Fondo**: mediana del marco exterior (1,25 % de cada lado).
- **Superficie**: bin modal cuantizado (pasos de 8) entre píxeles oscuros azulados
  (luminancia 5–50, B≥R), refinado con la mediana de ese bin.
- **Cian / Azul / Violeta / Magenta**: mediana del cuartil más brillante de los píxeles
  saturados (S>0,45, V>0,35) en cada franja de tono HSV —cian 168–205°, azul 205–250°,
  violeta 250–295°, magenta 295–345°—. `—` = familia sin muestra suficiente (magenta en
  24/108, rojo en 45/108, verde en 10/108): el magenta es acento, no base.
- **Borde**: mediana de píxeles saturados con gradiente fuerte (>55) a media resolución;
  mezcla cian/azul/violeta del contorno con glow, por eso sale azul grisáceo y no el núcleo.
- **Texto**: mediana de píxeles casi blancos (mín. RGB >185).
- **Neón %**: % de píxeles con S>0,45 y V>0,35.
- Layout: perfiles de filas/columnas de píxeles brillantes saturados (líneas largas) en
  8 representantes + escaneo de esquinas y perfiles de borde de tarjetas concretas.

## Tamaños

| Tamaño px | Imágenes | Relación alto/ancho |
|---|---:|---:|
| 976×2192 | 72 | 2,246 |
| 1008×2240 | 19 | 2,222 |
| 1088×2320 | 8 | 2,132 |
| 1008×2128 | 7 | 2,111 |
| 1024×2304 | 2 | 2,250 |

Total 39.317.732 bytes, mediana 363.121 bytes/imagen. No hay un único lienzo: al clonar
hay que trabajar en % de ancho/alto (o dp), nunca en px absolutos de una sola imagen.

## HEX globales medidos (mediana de las 108; p25–p75 entre imágenes)

| Rol | Mediana | p25 | p75 | Cobertura mediana |
|---|---|---|---|---:|
| Fondo (marco) | `#00031A` | `#000218` | `#00041B` | 55,4 % píxeles casi negros (lum. <16) |
| Superficie tarjeta (modal) | `#000B24` | `#000B24` | `#010B25` | — |
| Superficie interior sup. (muestra 001/002/003/005) | `#02142F`–`#021B3B` | — | — | degradado a `#000B23` abajo |
| Cian neón | `#3CC4EB` | `#30BEE5` | `#48CAF0` | 3,23 % |
| Azul neón/glow | `#355DBC` | `#2E58B5` | `#3962C2` | 12,04 % (domina: glow y superficies) |
| Violeta neón | `#7040DA` | `#6838CF` | `#7746E4` | 1,92 % |
| Magenta/rosa acento | `#D84E96` | `#B73F6F` | `#F162BA` | 0,04 % (máx. 1,73 %) |
| Verde estado OK | `#2EE982` | `#14E176` | `#3EF191` | 0,07 % |
| Rojo estado/destructivo | `#E4575C` | `#CE4C50` | `#EE6369` | 0,01 % |
| Borde (mediana gradiente) | `#3C5A95` | `#395691` | `#405D9A` | núcleo 1–3 px mucho más brillante |
| Texto principal | `#DFE7F2` | `#DCE4EF` | `#E1E9F4` | — |
| Texto secundario | `#7A87AA` | `#7684A7` | `#7D8BAE` | — |

Neón total: mediana 18,3 % de píxeles (mín. 8,9 % en 103 Confirmar detener servidor;
máx. 30,1 % en 021 Imagen). Luminancia media mediana 30,1/255: pantallas muy oscuras
con el color concentrado en bordes, iconos y botones. Por secciones, neón mediano:
principales 001–005 = 23,9 %; Multimedia 021–026 = 28,4 %; Más 006–020 = 19,4 %;
Auditoría 027–073 = 18,2 %; Terminal 074–099 = 16,8 %; Diálogos 100–108 = 13,0 %
(diálogos más sobrios, fondo atenuado).

### Tokens sólidos recomendados para clonar (derivados de lo medido)

No son «los HEX de la imagen» —no existen planos—, son el sólido que mejor aproxima
la mediana medida; el relieve exige degradados, no un solo color:

- `fondo = #00031A` + nebulosa muy tenue cian/violeta en bordes (nunca captura de fondo).
- `superficie = degradado vertical #021B3B → #000B24` (tarjeta), `#01061C` panel profundo.
- `cian = #3CC4EB`, `azul = #355DBC`, `violeta = #7040DA`, `magenta = #D84E96`.
- `borde = degradado diagonal cian (sup-izq) → azul → violeta/magenta (inf-der)`;
  sólido de reserva `#3C5A95`.
- `texto = #DFE7F2`, `textoSecundario = #7A87AA`, `ok = #2EE982`, `error = #E4575C`.
- Botón primario: degradado horizontal cian→azul→violeta (001 «Iniciar servidor»,
  100 «Descargar»); destructivo: contorno/texto rojo-rosa sobre superficie oscura.

## Layout común medido

Coordenadas en % del ancho (W) / alto (H) de cada imagen; px citados a 976 de ancho.
Conversión orientativa a dp suponiendo 390 dp de ancho (×0,40).

### Cabecera

- Barra de estado del sistema ~0–2,7 %H (hora izq., señal/wifi/batería der.): no clonar,
  es del sistema; en la app debe quedar el hueco/insets.
- Cabecera principal ~3,5–10 %H: baldosa de logo a la izquierda (≈3–14 %W, cuadrada,
  radio grande, borde degradado cian→violeta), título grande blanco con cola en degradado
  cian→violeta («Free**LLMAPI**», «Mod**elos**», «Más»), subtítulo en mayúsculas con
  tracking ancho en cian («INICIO», «MODELOS», «TERMINAL») + línea fina degradada con punto.
- Derecha: campana en círculo con punto rosa/cian y avatar circular con punto verde;
  variante Terminal/diálogos: campana + engranaje + menú ⋮, sin avatar.
- Subpantallas: migas en píldora/barra redondeada a ~10,3–14,5 %H («‹ Más › Auditoría»,
  último tramo en cian) y a veces héroe con icono hexagonal + título en mayúsculas
  (017 «AUDITORÍA») o título simple con botón atrás circular (082 «Termux»).
- Variantes a normalizar al clonar (inconsistencias de la generación): 003 mete la
  cabecera dentro de una barra con borde; 017 subtitula «INICIO» en Auditoría; 018/082/100
  cambian acciones y barra inferior (ver abajo). La estructura que se repite es
  logo+título+subtítulo+acciones; el contenido exacto varía por pantalla.

### Cuerpo, tarjetas y rejilla de 3 columnas

- Margen lateral 2,5–4,1 %W (24–40 px; ≈10–16 dp); contenido útil 92–95 %W.
- **Rejilla 3 columnas** (002, 005, 017, 018 módulos/distribuciones, 001 tipo de servidor
  y acceso rápido): columnas empiezan ≈3–4 %W, ≈34,7–35,6 %W y ≈66,9–67,3 %W; terminan
  ≈32,7–33,5 %W, ≈65–65,8 %W y ≈96,4–97,2 %W. Tarjeta ≈28,8–31 %W de ancho
  (281–303 px), separación entre columnas 1,8–2,6 %W (18–25 px; ≈7–10 dp).
- Alto de tarjeta según densidad: rejilla alta 002 ≈397 px (18,1 %H, paso vertical
  ≈420 px, 3 filas); media 005 ≈336 px (15,3 %H, paso ≈356 px, 5 filas);
  compacta 017/018 ≈260 px (11,9 %H, paso ≈282 px, 5 filas en Auditoría).
- Interior de celda: baldosa de icono centrada arriba (≈55–65 % del ancho de celda,
  cuadrada, radio 32–44 px, borde degradado y glow propio por color de módulo),
  etiqueta blanca centrada debajo (1–2 líneas) y subtítulo gris azulado pequeño
  («Pentesting», «APK · ADB · Frida»). Icono 3D/glossy grande: es el elemento dominante.
- **Tarjeta ancha** (001 servidor/All Uncensored, 002 IA local, 082 héroe y descarga):
  ancho completo, alto ≈12–19 %H, baldosa de icono a la izquierda (≈17–19 %W),
  título+subtítulo+chip de estado (píldora con punto: DETENIDO rojo, DESACTIVADO violeta,
  Operativo/Activo verde), y fila de 2 botones (primario degradado + secundario contorno)
  o botón ancho completo. Chip de versión/puerto arriba a la derecha.
- Listas/opciones (082, 100): filas anchas con radio, icono izq., título+subtítulo,
  radio/check a la derecha; opción elegida con borde cian-violeta brillante y fondo
  azulado más claro. Barra de progreso fina con borde neón y % a la derecha.
- Buscador (002): barra ancha radio ≈28–36 px, lupa cian, placeholder gris azulado y
  botón de filtros degradado pegado a la derecha dentro de la barra.
- Chat (003): panel grande con borde degradado ocupando ~13,5–79,8 %H, burbuja de
  mensaje con avatar, y fila de 5 acciones cuadradas (Adjuntar/Ajustes/Micrófono/
  Sugerir código/Limpiar) con borde de color por acción; «PRÓXIMAMENTE» rojo bajo Micrófono.

### Barra inferior

- Barra a todo ancho con borde superior neón y esquinas superiores redondeadas
  (radio ≈36–56 px); borde superior a ~90–92,5 %H, alto ≈7,5–10 %H incluyendo gesto.
- 5 destinos siempre: Inicio, Modelos, Chat, Claves, Más (icono + etiqueta).
- Seleccionado: píldora degradada cian→violeta con glow que envuelve icono+etiqueta
  (001 Inicio, 002 Modelos, 005/017 Más). Inconsistencia: en 018/082/100 el centro
  (Chat) es un botón circular elevado con destellos y el seleccionado solo se tiñe
  de cian con subrayado; en 003 Chat seleccionado es píldora central. Al clonar hay
  que elegir un solo patrón: el mayoritario en representantes es la píldora.

### Radios, bordes y relieve (lo que da el aspecto «futurista real»)

- Radio tarjeta exterior ≈18–28 px (1,8–2,9 %W; ≈7–11 dp); baldosa de icono 32–44 px
  (≈13–18 dp); botón 24–36 px; buscador 28–36 px; diálogo 40–56 px; chips píldora total.
- Borde: núcleo brillante de 1–3 px con salto de luminancia medido de ~30 a 218–255
  en ≤4 px (perfiles 001/002/005), degradado diagonal cian sup-izq → azul → violeta/
  magenta inf-der. No es un borde plano de 1 dp: sin degradado se ve plano.
- Glow exterior 10–30 px difuso del color del borde; resplandor interior que cae de
  ~75 a ~45 de luminancia en los primeros 8–20 px dentro de la tarjeta.
- Superficie cristal: degradado vertical `#021B3B` arriba → `#000B24` abajo, con
  brillo especular suave en la esquina sup-izq y nebulosa tenue detrás; sombra casi
  invisible sobre fondo `#00031A` (el relieve lo dan borde+glow, no la sombra).
- Estado seleccionado/activo: borde más brillante y grueso en apariencia (glow doble),
  fondo azulado más claro y punto/chip de color; inactivo: borde azul grisáceo tenue.
- Tipografía: sans geométrica/humanista, títulos semibold grandes blancos con cola en
  degradado, etiquetas de celda semibold centradas, subtítulos pequeños `#7A87AA`,
  subtítulo de cabecera en mayúsculas con tracking. Texto nunca gris neutro: siempre
  blanco azulado `#DFE7F2` / secundario azul grisáceo `#7A87AA`.

### Diálogos (100–108)

- Hoja centrada ≈82–90 %W (100: x≈9,8–89,9 %W), radio 40–56 px, borde degradado
  cian→violeta con glow fuerte, fondo de pantalla atenuado pero visible detrás.
- Icono circular grande centrado arriba, título blanco centrado, explicación en
  secundario, opciones en filas (ver arriba), progreso 0–100 y fila Cancelar
  (contorno) + acción primaria degradada. Neón mediano 13,0 %: más sobrios que el cuerpo.

## Tabla 108: mapeo pantalla y HEX medidos

Ruta según `INDICE.md`. `—` = familia sin muestra suficiente en esa imagen.

| # | Pantalla (ruta) | px | Fondo | Superficie | Cian | Azul | Violeta | Magenta | Borde | Texto | Neón % |
|---:|---|---|---|---|---|---|---|---|---|---|---:|
| 001 | Inicio | 976×2192 | `#00041B` | `#01061C` | `#40C4EB` | `#2456BC` | `#773DD8` | `#C94E96` | `#414D97` | `#E1E4ED` | 18.3 |
| 002 | Modelos | 976×2192 | `#00031A` | `#000B25` | `#44C6ED` | `#3560C1` | `#7035CC` | `#EA60BE` | `#3C559B` | `#E0E6F1` | 25.0 |
| 003 | Chat | 976×2192 | `#00010D` | `#01061B` | `#55BCE9` | `#415DA3` | `#6E35CF` | `#C0466F` | `#434E8B` | `#DBE0EE` | 9.1 |
| 004 | Claves | 976×2192 | `#00031B` | `#010B2B` | `#28C2F0` | `#2A63CE` | `#8245DD` | `#EF6EF6` | `#3D5693` | `#E2EAF1` | 24.9 |
| 005 | Más | 976×2192 | `#00031A` | `#010B2B` | `#54CEF5` | `#3D63C2` | `#834FE5` | `#ED52EF` | `#39509D` | `#DAE2EF` | 23.9 |
| 006 | Más > Multimedia | 976×2192 | `#00031B` | `#01061C` | `#47C9EE` | `#375CBE` | `#7A41E1` | `#E958B8` | `#3F559C` | `#DFE5F0` | 21.2 |
| 007 | Más > Agentes | 976×2192 | `#00041E` | `#000C2B` | `#48BFE6` | `#3C5EBD` | `#6F3BCD` | `#F46BC4` | `#3C549A` | `#E0E6F1` | 24.8 |
| 008 | Más > Analítica | 976×2192 | `#00041B` | `#000C2B` | `#48C9EE` | `#3B52C0` | `#7F41E7` | `#DB54B4` | `#3C5593` | `#DCE0EE` | 18.8 |
| 009 | Más > Registros | 976×2192 | `#00031B` | `#01061D` | `#48C1E7` | `#3759B4` | `#7649DB` | `#A13759` | `#3E4F8E` | `#E0E3EF` | 19.3 |
| 010 | Más > Ajustes | 976×2192 | `#00041A` | `#010C2B` | `#4CC5EC` | `#375DBA` | `#6F3BCC` | `#FA73E8` | `#3D5295` | `#DDE5F3` | 21.3 |
| 011 | Más > Acerca de | 976×2192 | `#000319` | `#000A24` | `#47CCF0` | `#3D5FC1` | `#7840E3` | `#FA72B8` | `#425594` | `#E0E4F3` | 19.0 |
| 012 | Más > Temas | 976×2192 | `#00031A` | `#010B23` | `#38D7F4` | `#2D5ACF` | `#8E36ED` | `#EA5AE2` | `#435C96` | `#DDE3F1` | 20.8 |
| 013 | Más > Acceso del sistema | 976×2192 | `#00041B` | `#010C2B` | `#3BC9F5` | `#2F5DC9` | `#7341DD` | `#E83779` | `#375495` | `#DBE3ED` | 21.9 |
| 014 | Más > Servidor híbrido | 976×2192 | `#00041A` | `#01051C` | `#43C8EC` | `#3259BF` | `#7E56EA` | `#C33C67` | `#3A609C` | `#D9E3EE` | 21.5 |
| 015 | Más > Acceso rápido | 976×2192 | `#000418` | `#01061B` | `#4DC2EA` | `#3765BE` | `#7649DD` | `#F07196` | `#3F5B96` | `#DDE6F0` | 18.8 |
| 016 | Más > IA local | 976×2192 | `#00041B` | `#010B24` | `#4DCBF6` | `#396CC9` | `#8345EB` | `#DD60BC` | `#3B5F9F` | `#DEE7F0` | 19.4 |
| 017 | Más > Auditoría | 976×2192 | `#000318` | `#000C25` | `#36BAEA` | `#36589F` | `#7B4FE3` | `#CE528D` | `#3B528A` | `#DFE6EE` | 12.8 |
| 018 | Más > Terminal | 1088×2320 | `#000218` | `#000C24` | `#35C7EB` | `#3D59B6` | `#7B48E8` | `#ED76F1` | `#325089` | `#E3E7F1` | 8.9 |
| 019 | Más > Agente de pantalla | 976×2192 | `#00021C` | `#020B23` | `#4FCDF7` | `#4164C6` | `#7848E5` | `#F569BB` | `#3C5899` | `#E2E8F1` | 17.5 |
| 020 | Más > Editor de diseño | 976×2192 | `#00031B` | `#010C2B` | `#48CBF3` | `#3967D4` | `#7F4AE9` | `#FA30A4` | `#3E589A` | `#E2ECF3` | 23.1 |
| 021 | Más > Multimedia > Imagen | 1008×2240 | `#00031B` | `#010B25` | `#41C6F3` | `#3F65CB` | `#7847D6` | `#F060C0` | `#40559A` | `#DDE5F4` | 30.1 |
| 022 | Más > Multimedia > Vídeo | 1008×2240 | `#01041E` | `#010B2B` | `#32CCF1` | `#395CBF` | `#773FE4` | `#EF62BA` | `#3D569E` | `#DFE7F4` | 29.5 |
| 023 | Más > Multimedia > Texto a voz | 976×2192 | `#00041B` | `#010B25` | `#3FCEF2` | `#3260CB` | `#7F42E9` | `#BC44A2` | `#3F57A0` | `#E0E7F5` | 25.3 |
| 024 | Más > Multimedia > Transcripción | 1008×2240 | `#00031B` | `#010B24` | `#38C7EC` | `#3359C1` | `#7740D4` | `#F65499` | `#3F5BA8` | `#E1EAF8` | 29.4 |
| 025 | Más > Multimedia > Embeddings | 976×2192 | `#00041A` | `#000A24` | `#50C9EF` | `#3661B5` | `#7E49E1` | `#F261AF` | `#385C9E` | `#D8E3ED` | 25.4 |
| 026 | Más > Multimedia > Búsqueda web | 976×2192 | `#00041B` | `#000A24` | `#42C2EB` | `#3665BA` | `#7A45D9` | `#F470BA` | `#385C9E` | `#E0ECF5` | 27.4 |
| 027 | Más > Auditoría > Android | 976×2192 | `#00041B` | `#000B24` | `#48BBDB` | `#3E62AA` | `#6442CF` | `#E23CA0` | `#39628D` | `#DFE6EF` | 18.5 |
| 028 | Más > Auditoría > iPhone/iOS | 976×2192 | `#00031B` | `#000A24` | `#43BAE1` | `#3D62B3` | `#7537D1` | `#9E3D6E` | `#3E5690` | `#D9DFEE` | 17.7 |
| 029 | Más > Auditoría > Red | 976×2192 | `#00041A` | `#000B24` | `#3EC8F0` | `#3359B8` | `#8A5FF6` | `#F259AA` | `#355B9D` | `#DEE8F3` | 28.9 |
| 030 | Más > Auditoría > Web/API | 976×2192 | `#00031B` | `#000B24` | `#51D0F0` | `#3A68C0` | `#7145D2` | `#9B3352` | `#3D5C9A` | `#DDE6EF` | 21.0 |
| 031 | Más > Auditoría > Linux | 976×2192 | `#00041C` | `#000C2B` | `#45BAE4` | `#3C67B9` | `#5B38B5` | `#9B3E75` | `#385C9C` | `#DAE4F0` | 25.3 |
| 032 | Más > Auditoría > Windows EXE | 976×2192 | `#00031C` | `#000B2B` | `#4ACAF9` | `#3C71C5` | `#713FDF` | `#9E406D` | `#3D5BA0` | `#D8E5F5` | 22.3 |
| 033 | Más > Auditoría > Código | 976×2192 | `#00031C` | `#020C2A` | `#42C3EA` | `#3158BE` | `#652AD0` | `#C64E8C` | `#415293` | `#E5EAF4` | 18.2 |
| 034 | Más > Auditoría > Nube/IoT | 976×2192 | `#00041C` | `#010B24` | `#41CBF0` | `#315BBF` | `#6434E1` | `#D44F94` | `#405797` | `#E5EBF6` | 19.1 |
| 035 | Más > Auditoría > Depuración USB | 976×2192 | `#00041C` | `#000B25` | `#43C4F0` | `#2856D2` | `#6A37E5` | `#D04D7A` | `#38589A` | `#E2E7F3` | 18.3 |
| 036 | Más > Auditoría > Depuración inalámbrica | 976×2192 | `#00041D` | `#010B25` | `#3CC0E5` | `#3456B6` | `#7746E1` | `#D85594` | `#3D5B99` | `#E3EDF7` | 18.6 |
| 037 | Más > Auditoría > Conexión USB universal | 976×2192 | `#00041B` | `#010B24` | `#2AC2EC` | `#2B62C7` | `#6836E4` | `#A83E6E` | `#3C5D97` | `#DEE8F5` | 18.6 |
| 038 | Más > Auditoría > Hallazgos | 976×2192 | `#00041C` | `#010B25` | `#2FC4E8` | `#2352D1` | `#832FE7` | `#C64A87` | `#585874` | `#E2E4EE` | 14.3 |
| 039 | Más > Auditoría > Plan | 976×2192 | `#000319` | `#01061C` | `#27C9F1` | `#355DD3` | `#6F3DE5` | `—` | `#3C5C99` | `#DBE3F5` | 16.5 |
| 040 | Más > Auditoría > Flujo | 1008×2240 | `#00041C` | `#000B25` | `#21C2EA` | `#1F53C6` | `#5B2ED2` | `#DE70C8` | `#385899` | `#E2E7F2` | 17.5 |
| 041 | Más > Auditoría > Android > Aplicaciones | 976×2192 | `#00031C` | `#000C2B` | `#4EBBE3` | `#3A62B7` | `#8B3DE2` | `#9A3F5A` | `#3D609D` | `#DCE4F1` | 25.3 |
| 042 | Más > Auditoría > Android > APK | 976×2192 | `#00041B` | `#000A24` | `#52CEF3` | `#3860B7` | `#6841C5` | `#CF4B8C` | `#38548D` | `#E0E7EF` | 19.9 |
| 043 | Más > Auditoría > Android > Ecosistema Android | 976×2192 | `#00041C` | `#000B2B` | `#42C5EF` | `#2F61B2` | `#6536BB` | `#CA3F7D` | `#365693` | `#DEE4ED` | 22.9 |
| 044 | Más > Auditoría > Android > Dispositivo | 976×2192 | `#00041C` | `#000B23` | `#4EBDEE` | `#3863C2` | `#7744EC` | `—` | `#3A5B8F` | `#DCE2EE` | 20.3 |
| 045 | Más > Auditoría > Android > Ecosistema Android > Root | 976×2192 | `#00041B` | `#000B24` | `#4FC8F2` | `#375BB5` | `#844FEB` | `#F863BA` | `#415A8C` | `#E4EAF1` | 12.6 |
| 046 | Más > Auditoría > Android > Ecosistema Android > Bootloader | 976×2192 | `#00031B` | `#000A24` | `#50CBF3` | `#3764B5` | `#6939C6` | `#FA66B8` | `#405D95` | `#E3E9F1` | 14.2 |
| 047 | Más > Auditoría > Android > Ecosistema Android > Vulnerabilidades | 976×2192 | `#00021B` | `#000A24` | `#4EC6ED` | `#3B5DAB` | `#7342C9` | `#BD3E7F` | `#46518A` | `#E2E8F2` | 11.8 |
| 048 | Más > Auditoría > Android > Ecosistema Android > Custom ROM | 976×2192 | `#00021C` | `#010C2A` | `#47C4E9` | `#3557BC` | `#7A3BD6` | `#E83CCE` | `#3C5A91` | `#E1E4EC` | 17.0 |
| 049 | Más > Auditoría > Android > Ecosistema Android > Recovery | 976×2192 | `#000420` | `#000C2B` | `#52C7F0` | `#3662AA` | `#6732C3` | `#D0509E` | `#405D96` | `#DEE9F3` | 18.1 |
| 050 | Más > Auditoría > Android > Ecosistema Android > Firmware | 976×2192 | `#00041B` | `#010D25` | `#51CBF0` | `#3D67B2` | `#7750D3` | `—` | `#41619B` | `#E3EAF2` | 15.2 |
| 051 | Más > Auditoría > Android > Ecosistema Android > Kernel | 976×2192 | `#00031A` | `#010B25` | `#50C3E9` | `#3A62B9` | `#6343BA` | `—` | `#3A5C99` | `#E6EDF5` | 13.0 |
| 052 | Más > Auditoría > Android > Ecosistema Android > Herramientas | 976×2192 | `#00041C` | `#000B25` | `#4ECCED` | `#3A61AE` | `#7549DD` | `—` | `#3D5A91` | `#DDE7F4` | 14.1 |
| 053 | Más > Auditoría > Android > Ecosistema Android > Particiones | 976×2192 | `#00031A` | `#000A24` | `#3BCAF4` | `#3864D1` | `#8549EE` | `#F966C6` | `#3A5A98` | `#E0E8F3` | 19.5 |
| 054 | Más > Auditoría > Android > Ecosistema Android > Sideload | 976×2192 | `#00031A` | `#000B25` | `#43CAF1` | `#3162B4` | `#673ACF` | `#B84264` | `#3F5B97` | `#DDE4F1` | 20.1 |
| 055 | Más > Auditoría > Android > Ecosistema Android > Archivos | 976×2192 | `#00031C` | `#000B25` | `#30CBF6` | `#2F5DC2` | `#894BEF` | `#CE4F9A` | `#3D5794` | `#D9E2F0` | 20.5 |
| 056 | Más > Auditoría > Android > Ecosistema Android > Repositorios | 976×2192 | `#00031B` | `#000A24` | `#34C7EF` | `#2C60CB` | `#814DEE` | `#F66AB6` | `#3C5D94` | `#E2EAF3` | 17.8 |
| 057 | Más > Auditoría > Android > Ecosistema Android > Compatibilidad | 976×2192 | `#00041A` | `#000B24` | `#31CAEB` | `#355BC4` | `#7E4CED` | `#F14EBC` | `#385E94` | `#E2E6F2` | 20.6 |
| 058 | Más > Auditoría > Android > Ecosistema Android > Diagnóstico | 976×2192 | `#00031B` | `#000B24` | `#46CEF0` | `#2D56BC` | `#7A37EA` | `#F7639D` | `#3A5D94` | `#E0E6F2` | 21.1 |
| 059 | Más > Auditoría > Android > Ecosistema Android > Instalación | 976×2192 | `#00031A` | `#000B25` | `#33CAE6` | `#3758B9` | `#7B50EB` | `#F669B0` | `#3A5693` | `#E3EBF5` | 17.4 |
| 060 | Más > Auditoría > Android > Ecosistema Android > Restauración | 976×2192 | `#00031B` | `#000A25` | `#24C3EB` | `#2859C6` | `#5C28DD` | `#FD62BA` | `#395895` | `#E3EAF6` | 17.3 |
| 061 | Más > Auditoría > Android > Ecosistema Android > IA | 1008×2240 | `#00041C` | `#000C24` | `#38BFD9` | `#3955B8` | `#6C46DC` | `—` | `#3B6496` | `#E3EBF5` | 22.0 |
| 062 | Más > Auditoría > iPhone/iOS > IPA | 1008×2240 | `#00041A` | `#000C24` | `#1EBDE2` | `#3B5FC4` | `#5726D5` | `#D05BB2` | `#426195` | `#DEE6EF` | 17.6 |
| 063 | Más > Auditoría > iPhone/iOS > Ecosistema iOS | 1008×2240 | `#00031A` | `#000B24` | `#48B8DC` | `#435DBC` | `#7245C6` | `#E6548E` | `#3F598F` | `#DCE5F0` | 15.2 |
| 064 | Más > Auditoría > iPhone/iOS > Ecosistema iOS > Jailbreak | 1008×2240 | `#00031A` | `#010B24` | `#47C3E7` | `#375AB7` | `#6D41DA` | `#FC64C3` | `#405B8C` | `#DFECF6` | 16.9 |
| 065 | Más > Auditoría > iPhone/iOS > Ecosistema iOS > Vulnerabilidades | 976×2192 | `#00031B` | `#010B24` | `#2DC3EC` | `#2658B4` | `#7146CB` | `#B84B77` | `#415380` | `#D8E1EE` | 16.4 |
| 066 | Más > Auditoría > iPhone/iOS > Ecosistema iOS > Firmware IPSW | 976×2192 | `#00041B` | `#000B24` | `#35C4EB` | `#385EBE` | `#713CE6` | `#F66690` | `#3B5C8E` | `#DBE1EC` | 14.6 |
| 067 | Más > Auditoría > iPhone/iOS > Ecosistema iOS > Herramientas | 976×2192 | `#00031C` | `#010C2A` | `#47BAE2` | `#335EB2` | `#6F49D5` | `#F868C4` | `#3A568F` | `#D3E0ED` | 19.4 |
| 068 | Más > Auditoría > iPhone/iOS > Ecosistema iOS > Repositorios | 976×2192 | `#00041D` | `#000B25` | `#2DC3ED` | `#3A65C0` | `#683CD5` | `#F173C0` | `#395690` | `#DCE1EF` | 20.1 |
| 069 | Más > Auditoría > iPhone/iOS > Ecosistema iOS > Compatibilidad | 1008×2240 | `#00031A` | `#010B25` | `#48D0F6` | `#315CC0` | `#6E33E7` | `—` | `#415F9C` | `#E1E8F4` | 19.7 |
| 070 | Más > Auditoría > iPhone/iOS > Ecosistema iOS > Diagnóstico | 976×2192 | `#00041C` | `#000B25` | `#43C2E4` | `#375EAC` | `#7349D0` | `#B04C72` | `#405A8D` | `#DBE4F0` | 16.1 |
| 071 | Más > Auditoría > iPhone/iOS > Ecosistema iOS > Instalación | 976×2192 | `#00031A` | `#010B24` | `#35BAE5` | `#2956BE` | `#7144D6` | `—` | `#445584` | `#DAE1ED` | 15.9 |
| 072 | Más > Auditoría > iPhone/iOS > Ecosistema iOS > Restauración | 976×2192 | `#00041B` | `#010D2A` | `#44CAEF` | `#2A58B6` | `#703CE0` | `#7C2943` | `#425A91` | `#D8DFEF` | 19.1 |
| 073 | Más > Auditoría > iPhone/iOS > Ecosistema iOS > Firma de apps | 1024×2304 | `#000219` | `#010B23` | `#2EB9E0` | `#2550B4` | `#704CD4` | `—` | `#3A5A92` | `#E2E9F0` | 16.9 |
| 074 | Más > Terminal > Estilo | 1008×2240 | `#000218` | `#01061B` | `#31BCDD` | `#3F5DAD` | `#774FD5` | `#FB74F7` | `#3A5791` | `#E3E9F0` | 9.8 |
| 075 | Más > Terminal > API | 1008×2240 | `#000218` | `#010B22` | `#12BEE8` | `#2350BD` | `#5D34D9` | `—` | `#345994` | `#E0E9F5` | 14.7 |
| 076 | Más > Terminal > Boot | 1008×2128 | `#000219` | `#00091C` | `#29C2EE` | `#1760C6` | `#633CD5` | `—` | `#32579A` | `#D8EBF4` | 16.7 |
| 077 | Más > Terminal > Tasker | 1088×2320 | `#00031B` | `#000B25` | `#3CC3E9` | `#3766B4` | `#6539CF` | `#CA446F` | `#396095` | `#E4EEF2` | 16.7 |
| 078 | Más > Terminal > Float | 1088×2320 | `#00031C` | `#000C25` | `#22BAE7` | `#2A57AD` | `#7745E3` | `—` | `#345E98` | `#DFE9F4` | 20.2 |
| 079 | Más > Terminal > Widget | 1088×2320 | `#000219` | `#000C25` | `#39C1E3` | `#3B57B4` | `#7643DD` | `—` | `#3D5D99` | `#DFEAF4` | 17.7 |
| 080 | Más > Terminal > Estilo > Colores | 1088×2320 | `#000218` | `#000B25` | `#18CBF2` | `#285ACA` | `#6F26E2` | `#F23CB2` | `#3A5692` | `#D7E4F6` | 19.3 |
| 081 | Más > Terminal > Estilo > Fuentes | 1088×2320 | `#000218` | `#000C24` | `#2EC8ED` | `#3459C1` | `#764ECF` | `#D9669E` | `#375A95` | `#DDE6F5` | 13.6 |
| 082 | Más > Terminal > Distribución > Termux | 1008×2240 | `#00021A` | `#000B24` | `#20B7E2` | `#2C55C4` | `#5921E7` | `—` | `#3B609A` | `#E1E8F3` | 18.9 |
| 083 | Más > Terminal > Distribución > Kali | 1008×2240 | `#000218` | `#010C24` | `#2BBCE5` | `#275BBA` | `#652BCA` | `—` | `#355C98` | `#DCE5EF` | 19.9 |
| 084 | Más > Terminal > Distribución > Parrot | 1088×2320 | `#000218` | `#000B25` | `#2DBDE2` | `#2E58B3` | `#6D3CDA` | `#EB497F` | `#385A99` | `#E4E9F2` | 21.6 |
| 085 | Más > Terminal > Distribución > Debian | 1008×2240 | `#000319` | `#000C25` | `#27BADF` | `#365AA8` | `#6F4DBF` | `#D73262` | `#3E689C` | `#E0E9F3` | 16.6 |
| 086 | Más > Terminal > Distribución > Ubuntu | 1008×2240 | `#000416` | `#010D22` | `#36B7DD` | `#2F61AC` | `#6D44B2` | `#92476E` | `#4D617D` | `#E2EBF3` | 13.0 |
| 087 | Más > Terminal > Distribución > Arch | 1008×2128 | `#000216` | `#010C23` | `#32BEE6` | `#295DAA` | `#6340C4` | `—` | `#386396` | `#DFEAF5` | 15.0 |
| 088 | Más > Terminal > Distribución > Fedora | 1008×2240 | `#000218` | `#000B24` | `#44C8F1` | `#1F5EBE` | `#6B40E4` | `#8D425B` | `#33609D` | `#E1EAF3` | 19.6 |
| 089 | Más > Terminal > Distribución > Alpine | 1008×2128 | `#000218` | `#000B24` | `#28CDF3` | `#2E59C9` | `#603BDC` | `—` | `#375F9B` | `#DCE8F6` | 17.2 |
| 090 | Más > Terminal > Distribución > NetHunter | 1008×2240 | `#000215` | `#000B24` | `#28CDF5` | `#2E56CC` | `#6C3DE2` | `—` | `#335795` | `#DEE9F3` | 17.0 |
| 091 | Más > Terminal > Distribución > BlackArch | 1024×2304 | `#000217` | `#000B24` | `#22CBF3` | `#2D5CD6` | `#6838E5` | `—` | `#375595` | `#DBEBF9` | 18.7 |
| 092 | Más > Terminal > Distribución > BackBox | 1008×2128 | `#000217` | `#000B24` | `#31CAEB` | `#3057BA` | `#6C3DDC` | `#B55C79` | `#365B93` | `#DFE9F5` | 17.1 |
| 093 | Más > Terminal > Distribución > Pentoo | 1008×2240 | `#000218` | `#01061B` | `#36C8E5` | `#3456B7` | `#6837D5` | `—` | `#3D5991` | `#DDE6F2` | 13.6 |
| 094 | Más > Terminal > Distribución > openSUSE | 1008×2128 | `#010218` | `#000C23` | `#31B9D3` | `#304FB8` | `#6038C8` | `—` | `#37608F` | `#D8E9EC` | 14.9 |
| 095 | Más > Terminal > Distribución > Void | 1008×2128 | `#000216` | `#01061B` | `#36BEE0` | `#3355B2` | `#642FCB` | `—` | `#3C5D8E` | `#DCE4EF` | 12.2 |
| 096 | Más > Terminal > Distribución > Gentoo | 1008×2128 | `#000219` | `#000B24` | `#2DC0E6` | `#3754C3` | `#6C3AE3` | `—` | `#3C5494` | `#DDE1F2` | 13.5 |
| 097 | Más > Terminal > Distribución > Manjaro | 1008×2240 | `#010218` | `#010D24` | `#37B3C5` | `#3E549D` | `#7146D7` | `#CE3E65` | `#38688A` | `#E4EDF4` | 14.8 |
| 098 | Más > Terminal > Distribución > Artix | 976×2192 | `#000218` | `#000B24` | `#2BC7F3` | `#1D5CC2` | `#6B44D1` | `#F13598` | `#37589D` | `#DFE9F3` | 21.6 |
| 099 | Más > Terminal > Distribución > NixOS | 976×2192 | `#000219` | `#000B24` | `#25BEE8` | `#2361BF` | `#623FBB` | `#743648` | `#365C9D` | `#DBE9F7` | 20.8 |
| 100 | Diálogos > Descargar distribución | 1088×2320 | `#000116` | `#000B24` | `#35BFE5` | `#2F5BC1` | `#7144CE` | `—` | `#3D5F9A` | `#DEE9F3` | 15.5 |
| 101 | Diálogos > Ordenar catálogo local | 976×2192 | `#000212` | `#020B23` | `#4CC8EF` | `#3759C4` | `#7040E1` | `#A75069` | `#455899` | `#DFE4EF` | 13.0 |
| 102 | Diálogos > Cambiar modelo Chat | 976×2192 | `#000207` | `#040C23` | `#49B8E4` | `#335EBC` | `#6638D7` | `#823B55` | `#3F5695` | `#DFE6F1` | 13.4 |
| 103 | Diálogos > Confirmar detener servidor | 976×2192 | `#000210` | `#010615` | `#3A94BA` | `#3861B1` | `#5C3392` | `#972F5A` | `#464E84` | `#E1D9E6` | 8.9 |
| 104 | Diálogos > Compartir endpoint | 976×2192 | `#000210` | `#020B24` | `#4AB0E7` | `#2465BF` | `#6A40C8` | `#904261` | `#414D91` | `#E7ECF9` | 17.7 |
| 105 | Diálogos > Puerto ocupado | 976×2192 | `#000311` | `#010B1C` | `#2DA3CD` | `#2453AF` | `#4A28A1` | `#89395B` | `#4A5A7C` | `#DCE3F1` | 10.4 |
| 106 | Diálogos > Sin conexión | 976×2192 | `#000106` | `#020B1C` | `#2FADD7` | `#3864B7` | `#5937A5` | `#AF4973` | `#415587` | `#D9E4F0` | 11.9 |
| 107 | Diálogos > Primera configuración | 976×2192 | `#000214` | `#030B24` | `#31B3E6` | `#3E62BB` | `#6839D4` | `#A44672` | `#42579C` | `#D3E2F2` | 17.2 |
| 108 | Diálogos > Actualizar aplicación | 976×2192 | `#01020A` | `#010612` | `#43C0E8` | `#2F63C1` | `#6E4DC2` | `#762D54` | `#445D94` | `#DCE9F6` | 12.8 |

## Notas para la clonación

1. Clonar por sistema (cabecera, tarjeta ancha, celda 3 col., chip, botón primario/
   contorno, barra inferior, diálogo) y componer las 108; no 108 pantallas a mano.
2. El azul `#355DBC` domina la cobertura (12,0 % mediano): si solo se usan cian y
   violeta puros, el resultado se verá más saturado que las referencias.
3. Magenta solo como acento puntual (0,04 % mediano; Multimedia y Favoritos lo suben):
   usarlo en bordes inf-der, iconos concretos y estados, no como superficie.
4. Normalizar las inconsistencias de generación (subtítulo de 017, cabecera en barra
   de 003, Chat circular vs. píldora, acciones de cabecera) a un patrón único.
5. Verificar la clonación comparando capturas contra estas referencias con SSIM y
   clase, sin llamarla 1:1 si no lo es; los iconos 3D glossy son la mayor distancia
   probable si se sustituyen por iconos planos de línea.
