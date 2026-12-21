#!/bin/bash
set -u
MODO="${1:-}"
adb devices
# Resolución/densidad de las referencias 001-005 (976x2192 px): fijar ANTES
# de instalar/lanzar para que la app nazca ya a ese tamaño y las métricas
# sean píxel a píxel sin reescalar. 380 dpi => 976*160/380 = 410,9 dp de
# ancho (~411 dp) y 2192*160/380 = 922,9 dp de alto. (Antes: 1008x2240 con
# la densidad del perfil pixel_6, 420 dpi = 384 dp, otra escala de layout.)
adb shell settings put global hide_error_dialogs 1
adb shell wm size 976x2192
adb shell wm density 380
adb shell wm size
adb shell wm density
adb install -r app/build/outputs/apk/debug/*.apk || exit 1
adb shell pm grant com.dujani.freellmapi android.permission.POST_NOTIFICATIONS || true
mkdir -p capturas-adb
dismiss_anr() {
  [ "$MODO" = "001-020" ] && return 0
  # El ANR de Quickstep del emulador contamina capturas pese a
  # hide_error_dialogs; si aparece, tocar "Wait" (976x2192) y esperar.
  if adb shell uiautomator dump /sdcard/win.xml > /dev/null 2>&1; then
    if adb shell cat /sdcard/win.xml 2>/dev/null | grep -q "Quickstep"; then
      echo "ANR Quickstep detectado, tocando Wait"
      adb shell input tap 340 1210
      sleep 3
    fi
  fi
}
cap() {
  adb shell am force-stop com.dujani.freellmapi
  esc=$(printf %s "$2" | sed 's/ /\\ /g')
  adb shell am start -n com.dujani.freellmapi/.MainActivity --es seccion $esc > /dev/null
  sleep 4
  dismiss_anr
  adb exec-out screencap -p > "capturas-adb/$1.png"
  # Reintento si la captura salió negra/vacía (arranque lento en emulador)
  tam=$(stat -c%s "capturas-adb/$1.png" 2>/dev/null || echo 0)
  if [ "$tam" -lt 50000 ]; then
    echo "captura $1 pequeña ($tam), reintentando"
    sleep 6
    adb exec-out screencap -p > "capturas-adb/$1.png"
  fi
  echo "capturada $1 ($2)"
}
if [ "$MODO" = "001-020" ]; then
  cap 01-Inicio inicio
  adb shell am force-stop com.dujani.freellmapi
  adb shell am start -n com.dujani.freellmapi/.MainActivity --es seccion inicio > /dev/null
  sleep 5
  adb shell input swipe 488 1500 488 350 500; sleep 1
  adb shell input swipe 488 1500 488 350 500; sleep 1
  adb shell input swipe 488 1500 488 350 500; sleep 1
  adb exec-out screencap -p > "capturas-adb/01b-Inicio-Acceso.png"
  echo "capturada 01b-Inicio-Acceso (Motor + Acceso debajo)"
  cap 02-Modelos modelos; cap 03-Chat chat
  cap 04-Claves claves; cap 05-Mas mas; cap 06-Multimedia multimedia
  cap 07-Agentes agentes; cap 08-Analitica analitica; cap 09-Registros registros
  cap 10-Ajustes ajustes; cap 09b-Acerca acerca; cap 11-Temas temas
  cap 12-Acceso-del-sistema acceso-sistema; cap 13-Servidor-hibrido hibrido
  cap 14-Acceso-rapido acceso-rapido; cap 15-IA-local ia-local
  cap 16-Auditoria auditoria; cap 32-Terminal terminal
  cap 39-Agente-de-pantalla agente-pantalla; cap 40-Editor-de-diseno editor-diseno
  cap 35-Depuracion-USB "auditoria:Depuración USB"
  cap 36-Depuracion-inalambrica "auditoria:Depuración inalámbrica"
  cap 37-USB-universal "auditoria:Conexión USB universal"
  ls -lh capturas-adb; ls capturas-adb | wc -l; exit 0
fi
adb shell am force-stop com.dujani.freellmapi
adb shell am start -n com.dujani.freellmapi/.MainActivity --es seccion inicio > /dev/null
sleep 9
dismiss_anr
adb exec-out screencap -p > "capturas-adb/01-Inicio.png"
echo "capturada 01-Inicio (inicio, arranque en frio)"
cap 02-Modelos modelos
cap 03-Chat chat
cap 04-Claves claves
cap 05-Mas mas
cap 06-Multimedia multimedia
cap 07-Agentes agentes
cap 08-Analitica analitica
cap 09-Registros registros
cap 10-Ajustes ajustes
cap 09b-Acerca acerca
cap 11-Temas temas
cap 12-Acceso-del-sistema acceso-sistema
cap 13-Servidor-hibrido hibrido
cap 14-Acceso-rapido acceso-rapido
cap 15-IA-local ia-local
cap 16-Auditoria auditoria
cap 17-Android "auditoria:Android"
cap 18-Aplicaciones-instaladas "auditoria:Aplicaciones"
cap 19-Ecosistema-Android "auditoria:EcosistemaAndroid"
cap 20-APK "auditoria:APK"
cap "21-iPhone-iOS" "auditoria:iPhone/iOS"
cap 22-Ecosistema-iPhone-iOS "auditoria:EcosistemaIos"
cap 23-Red "auditoria:Red"
cap "24-Web-API" "auditoria:Web/API"
cap 25-Linux "auditoria:Linux"
cap "26-Windows-EXE" "auditoria:Windows EXE"
cap "27-Codigo" "auditoria:Código"
cap "28-Nube-IoT" "auditoria:Nube/IoT"
cap "29-Depuracion-USB" "auditoria:Depuración USB"
cap "30-Depuracion-inalambrica" "auditoria:Depuración inalámbrica"
cap "31-Conexion-USB-universal" "auditoria:Conexión USB universal"
cap 32-Terminal terminal
cap 32-Terminal-futurista terminal
cap "32.5 - Terminal unificar complementos" terminal
cap "33-IA-Terminal" "terminal:ia"
cap "34-IA-Manual" "terminal:ia_manual"
cap "35-Manual-Terminal" "terminal:manual"
cap 36-Hallazgos "auditoria:Hallazgos"
cap 37-Plan "auditoria:Plan"
cap 38-Flujo "auditoria:Flujo"
cap 39-Agente-de-pantalla agente-pantalla
cap 40-Editor-de-diseno editor-diseno
cap 41-Multimedia-Imagen "multimedia:Imagen"
cap 42-Multimedia-Video "multimedia:Vídeo"
cap 43-Multimedia-Texto-a-voz "multimedia:Texto a voz"
cap 44-Multimedia-Transcripcion "multimedia:Transcripción"
cap 45-Multimedia-Embeddings "multimedia:Embeddings"
cap 46-Multimedia-Busqueda-web "multimedia:Búsqueda web"
cap 47-Auditoria-Android "auditoria:Android"
cap 48-Auditoria-iPhone-iOS "auditoria:iPhone/iOS"
cap 49-Auditoria-Red "auditoria:Red"
cap "50-Auditoria-Web-API" "auditoria:Web/API"
cap 51-Auditoria-Linux "auditoria:Linux"
cap "52-Auditoria-Windows-EXE" "auditoria:Windows EXE"
cap 53-Auditoria-Codigo "auditoria:Código"
cap 54-Auditoria-Nube-IoT "auditoria:Nube/IoT"
cap 55-Auditoria-Depuracion-USB "auditoria:Depuración USB"
cap 56-Auditoria-Depuracion-inalambrica "auditoria:Depuración inalámbrica"
cap 57-Auditoria-Conexion-USB-universal "auditoria:Conexión USB universal"
cap 58-Auditoria-Hallazgos "auditoria:Hallazgos"
cap 59-Auditoria-Plan "auditoria:Plan"
cap 60-Auditoria-Flujo "auditoria:Flujo"
cap 61-Auditoria-Android-Aplicaciones "auditoria:Aplicaciones"
cap 62-Auditoria-Android-APK "auditoria:APK"
cap 63-Auditoria-Android-Ecosistema "auditoria:EcosistemaAndroid"
cap 64-Auditoria-Android-Dispositivo "auditoria:Dispositivo"
cap 65-Auditoria-Android-Ecosistema-Root "auditoria:Root"
cap 66-Auditoria-Android-Ecosistema-Bootloader "auditoria:Bootloader"
cap 67-Auditoria-Android-Ecosistema-Vulnerabilidades "auditoria:Vulnerabilidades"
cap 68-Auditoria-Android-Ecosistema-CustomROM "auditoria:CustomROM"
cap 69-Auditoria-Android-Ecosistema-Recovery "auditoria:Recovery"
cap 70-Auditoria-Android-Ecosistema-Firmware "auditoria:Firmware"
cap 71-Auditoria-Android-Ecosistema-Kernel "auditoria:Kernel"
cap 72-Auditoria-Android-Ecosistema-Herramientas "auditoria:Herramientas"
cap 73-Auditoria-Android-Ecosistema-Particiones "auditoria:Particiones"
cap 74-Auditoria-Android-Ecosistema-Sideload "auditoria:Sideload"
cap 75-Auditoria-Android-Ecosistema-Archivos "auditoria:Archivos"
cap 76-Auditoria-Android-Ecosistema-Repositorios "auditoria:Repositorios"
cap 77-Auditoria-Android-Ecosistema-Compatibilidad "auditoria:Compatibilidad"
cap 78-Auditoria-Android-Ecosistema-Diagnostico "auditoria:Diagnostico"
cap 79-Auditoria-Android-Ecosistema-Instalacion "auditoria:Instalacion"
cap 80-Auditoria-Android-Ecosistema-Restauracion "auditoria:Restauracion"
cap 81-Auditoria-Android-Ecosistema-IA "auditoria:IA"
cap 82-Auditoria-iPhone-IPA "auditoria:IPA"
cap 83-Auditoria-iPhone-Ecosistema-iOS "auditoria:EcosistemaIos"
cap 84-Auditoria-iPhone-Ecosistema-Jailbreak "auditoria:Jailbreak"
cap 85-Auditoria-iPhone-Ecosistema-Vulnerabilidades "auditoria:VulnerabilidadesIos"
cap 86-Auditoria-iPhone-Ecosistema-Firmware-IPSW "auditoria:FirmwareIpsw"
cap 87-Auditoria-iPhone-Ecosistema-Herramientas "auditoria:HerramientasIos"
cap 88-Auditoria-iPhone-Ecosistema-Repositorios "auditoria:RepositoriosIos"
cap 89-Auditoria-iPhone-Ecosistema-Compatibilidad "auditoria:CompatibilidadIos"
cap 90-Auditoria-iPhone-Ecosistema-Diagnostico "auditoria:DiagnosticoIos"
cap 91-Auditoria-iPhone-Ecosistema-Instalacion "auditoria:InstalacionIos"
cap 92-Auditoria-iPhone-Ecosistema-Restauracion "auditoria:RestauracionIos"
cap 93-Auditoria-iPhone-Ecosistema-Firma-de-apps "auditoria:FirmaAppsIos"
cap 94-Terminal-Estilo "terminal:estilo"
cap 95-Terminal-API "terminal:api"
cap 96-Terminal-Boot "terminal:boot"
cap 97-Terminal-Tasker "terminal:tasker"
cap 98-Terminal-Float "terminal:float"
cap 99-Terminal-Widget "terminal:widget"
cap 100-Terminal-Estilo-Colores "terminal:colores"
cap 101-Terminal-Estilo-Fuentes "terminal:fuentes"
cap 102-Terminal-Distribucion-Termux "terminal:termux"
cap 103-Terminal-Distribucion-Kali "terminal:kali"
cap 104-Terminal-Distribucion-Parrot "terminal:parrot"
cap 105-Terminal-Distribucion-Debian "terminal:debian"
cap 106-Terminal-Distribucion-Ubuntu "terminal:ubuntu"
cap 107-Terminal-Distribucion-Arch "terminal:arch"
cap 108-Terminal-Distribucion-Fedora "terminal:fedora"
cap 109-Terminal-Distribucion-Alpine "terminal:alpine"
cap 110-Terminal-Distribucion-NetHunter "terminal:nethunter"
cap 111-Terminal-Distribucion-BlackArch "terminal:blackarch"
cap 112-Terminal-Distribucion-BackBox "terminal:backbox"
cap 113-Terminal-Distribucion-Pentoo "terminal:pentoo"
cap 114-Terminal-Distribucion-openSUSE "terminal:opensuse"
cap 115-Terminal-Distribucion-Void "terminal:void"
cap 116-Terminal-Distribucion-Gentoo "terminal:gentoo"
cap 117-Terminal-Distribucion-Manjaro "terminal:manjaro"
cap 118-Terminal-Distribucion-Artix "terminal:artix"
cap 119-Terminal-Distribucion-NixOS "terminal:nixos"
cap 120-Dialogos-Descargar-distribucion "terminal:descargar"
cap 121-Dialogos-Ordenar-catalogo-local "dialogo:ordenar"
cap 122-Dialogos-Cambiar-modelo-Chat "dialogo:cambiar-modelo"
cap 123-Dialogos-Confirmar-detener-servidor "dialogo:detener"
cap 124-Dialogos-Compartir-endpoint "dialogo:compartir"
cap 125-Dialogos-Puerto-ocupado "dialogo:puerto-ocupado"
cap 126-Dialogos-Sin-conexion "dialogo:sin-conexion"
cap 127-Dialogos-Primera-configuracion "dialogo:primera-configuracion"
cap 128-Dialogos-Actualizar-aplicacion "dialogo:actualizar"
adb logcat -d -s Motor3D:V AndroidRuntime:E > capturas-adb/logcat-motor3d.txt || true
ls -lh capturas-adb

ls capturas-adb | wc -l
