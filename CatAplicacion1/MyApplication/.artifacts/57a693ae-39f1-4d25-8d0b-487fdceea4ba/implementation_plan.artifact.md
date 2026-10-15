# Creación de Pantalla de Login

Este plan detalla la creación de una pantalla de inicio de sesión (Login) funcional, incluyendo el diseño de la interfaz de usuario, la lógica básica de validación y la navegación.

## User Review Required

> [!IMPORTANT]
> Se establecerá la nueva `LoginActivity` como la actividad de inicio (Launcher) en el `AndroidManifest.xml`. Esto significa que la aplicación se abrirá directamente en la pantalla de login.

## Proposed Changes

### Interfaz de Usuario (Resources)

#### [MODIFY] [strings.xml](file:///C:/Users/claseslab7/AndroidStudioProjects/MyApplication/app/src/main/res/values/strings.xml)
Añadir cadenas de texto para etiquetas, pistas (hints) y mensajes de error.

#### [NEW] [activity_login.xml](file:///C:/Users/claseslab7/AndroidStudioProjects/MyApplication/app/src/main/res/layout/activity_login.xml)
Crear el diseño de la pantalla de login utilizando `ConstraintLayout` y componentes de Material Design (`TextInputLayout`, `TextInputEditText`, `Button`).

---

### Lógica y Navegación

#### [NEW] [LoginActivity.kt](file:///C:/Users/claseslab7/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/LoginActivity.kt)
Implementar la actividad que manejará:
- La captura de datos de usuario y contraseña.
- Validación básica (campos no vacíos, formato de email).
- Simulación de inicio de sesión.
- Navegación a `MainActivity` tras un inicio de sesión exitoso.

#### [MODIFY] [AndroidManifest.xml](file:///C:/Users/claseslab7/AndroidStudioProjects/MyApplication/app/src/main/AndroidManifest.xml)
Registrar `LoginActivity` y configurarla como la actividad principal (Launcher), moviendo el intent-filter de `MainActivity` a `LoginActivity`.

## Verification Plan

### Manual Verification
- Desplegar la aplicación en el dispositivo/emulador.
- Verificar que la pantalla de Login sea la primera en aparecer.
- Probar validaciones (dejar campos vacíos, email mal formado).
- Ingresar datos válidos y verificar que navega correctamente a la "Hello World" (MainActivity).
