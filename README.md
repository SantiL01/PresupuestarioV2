# Presupuestario

Aplicación Android para crear y gestionar **presupuestos**, **clientes** y **cobros** de un pequeño negocio o trabajador independiente. Funciona 100 % offline: todos los datos se guardan en el teléfono con una base de datos local (Room / SQLite).

> Proyecto académico — **INCADE**, Tecnicatura en Programación e Innovación Tecnológica, materia **Programación Móvil** (Prof. Miño Lucas Juan). Grupo 1 — Turno Noche.

---

## Funcionalidades

### Cuenta y sesión
- Registro e inicio de sesión con correo y contraseña (las contraseñas se guardan hasheadas con PBKDF2 + salt, nunca en texto plano).
- La sesión queda abierta hasta que el usuario la cierra desde **Mi cuenta**.
- El saludo de la pantalla de inicio muestra el nombre del usuario.

### Presupuestos
- Crear presupuestos con cliente, descripción del servicio e ítems (descripción, cantidad, unidad y precio unitario); el total se calcula solo.
- Al tocar un presupuesto de la lista: **Ver detalle**, **Editar**, **Cambiar estado** (Borrador, Enviado, Aprobado, Rechazado) y **Borrar**.
- Búsqueda por cliente o código.
- **Exportar a PDF** desde el formulario o desde el detalle. El archivo se guarda en `Descargas/Presupuestario` y se puede abrir o compartir (WhatsApp, mail, etc.).

### Clientes
- Alta de clientes (nombre, correo, teléfono) y búsqueda.
- **Ficha del cliente** con sus datos, cantidad de presupuestos, total presupuestado y la lista de todos sus presupuestos.

### Cobros
- Cada presupuesto genera automáticamente un cobro pendiente; también se pueden registrar cobros manualmente.
- Estados: Pendiente, Vencido y Pagado. La pantalla de inicio resume lo pendiente de cobro.
- Al editar un presupuesto, su cobro se actualiza. Si el cobro ya está **pagado**, el presupuesto no se puede borrar ni cambiar de monto.

### Preferencias (Mi cuenta)
- **Plazo de vencimiento** de los cobros nuevos: 15, 30, 60 o 90 días.
- **Modo oscuro** propio de la app (independiente del tema del teléfono).

---

## Tecnologías

| Área | Tecnología |
|---|---|
| Lenguaje | Java 11 |
| Plataforma | Android — minSdk 24 (Android 7.0), targetSdk 37 |
| Arquitectura | MVVM con `ViewModel` + `LiveData` (AndroidX Lifecycle) |
| Persistencia | Room (SQLite) y `SharedPreferences` |
| Interfaz | Fragments, RecyclerView, CardView, Material Components 3 |
| PDF | `android.graphics.pdf.PdfDocument` (API nativa, sin librerías externas) |
| Build | Gradle con Android Gradle Plugin |

---

## Arquitectura

El proyecto sigue el patrón **MVVM**:

```
Vista (Activity / Fragment)  ──observa──▶  ViewModel  ──llama──▶  DataManager (repositorio)  ──▶  Room (DAOs)
        ▲                                      │
        └──────────── LiveData ◀───────────────┘
```

- **Vistas** (`ui.controladores`): solo inflan layouts, configuran listeners, delegan acciones al ViewModel y observan sus `LiveData`. Los fragments heredan de `BaseFragment`, que centraliza el renderizado de estados.
- **ViewModels** (`ui.viewmodels`): contienen la lógica de la pantalla y heredan de `BaseViewModel`, que expone `status` y `errorMessage` y ejecuta tareas en segundo plano con `runInBackground`.
- **Estados de UI**: la enumeración `UiStatus` (`LOADING`, `SUCCESS`, `EMPTY`, `ERROR`) define qué se muestra en cada momento.
- **Repositorio**: `DataManager` (singleton) es la única puerta de acceso a la base de datos y convierte las entidades de Room en modelos de dominio.
- **Hilos**: `AppExecutors` provee un pool de hilos para disco (`diskIO`) y un ejecutor para el hilo principal; ninguna consulta a Room se hace en el hilo principal.

---

## Estructura de carpetas

```
app/src/main/java/com/example/presupuestariov2/
├── data/
│   ├── local/          Entidades Room, DAOs y AppDatabase
│   ├── modelos/        Modelos de dominio (Budget, BudgetItem, Client, Receivable, User…)
│   ├── remote/         Reservado para futuras conexiones a APIs (Retrofit)
│   └── repository/     DataManager (repositorio central)
├── ui/
│   ├── adaptadores/    Adaptadores de RecyclerView
│   ├── controladores/  Activities y Fragments (+ base/BaseFragment)
│   └── viewmodels/     ViewModels (+ base/BaseViewModel y state/UiStatus)
└── utils/              AppExecutors, FormatUtils, PreferencesManager, HashUtils, PdfExporter
```

Recursos en `app/src/main/res/`: `layout/`, `drawable/`, `values/` (paleta clara) y `values-night/` (paleta oscura).

### Pantallas principales

| Pantalla | Fragment / Activity |
|---|---|
| Inicio de sesión / registro | `LoginActivity` |
| Contenedor con barra inferior | `MainActivity` |
| Inicio | `HomeFragment` |
| Presupuestos | `PresupuestosFragment` |
| Nuevo / editar presupuesto | `NuevoPresupuestoFragment` |
| Detalle de presupuesto | `PresupuestoDetalleFragment` |
| Clientes | `ClientesFragment` |
| Ficha del cliente | `ClienteDetalleFragment` |
| Cobros | `CobrosFragment` |
| Mi cuenta | `MasFragment` |

---

## Base de datos

Base local `presupuestario.db` (Room, versión 2):

| Tabla | Contenido | Relaciones |
|---|---|---|
| `users` | Cuentas de usuario (nombre, correo único, hash y salt de la contraseña) | — |
| `clients` | Clientes (nombre, correo único, teléfono) | — |
| `budgets` | Presupuestos (código único, fecha, descripción, total, estado) | `clientId` → `clients` |
| `budget_items` | Ítems de cada presupuesto | `budgetId` → `budgets` |
| `receivables` | Cobros (código, monto, vencimiento, estado) | `clientId` → `clients`, `budgetId` → `budgets` |

Las claves foráneas usan **borrado en cascada**: al borrar un presupuesto se eliminan sus ítems y su cobro.

En la primera ejecución se cargan datos de ejemplo (dos clientes y el presupuesto `#00125`) para poder probar la app.

`SharedPreferences` guarda la sesión activa, el plazo de vencimiento y el modo oscuro.

---

## Cómo ejecutar el proyecto

### Requisitos
- Android Studio (versión reciente, con el JDK incluido).
- Un emulador o un dispositivo con Android 7.0 o superior.

### Pasos
1. Clonar el repositorio y abrir la carpeta en Android Studio.
2. Esperar a que Gradle sincronice las dependencias.
3. Ejecutar la configuración **app** sobre un emulador o dispositivo.

También se puede compilar desde la terminal:

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/`.

### Primer uso
1. Al abrir la app, tocar **"¿No tenés cuenta? Registrate"** y crear una cuenta.
2. Ya dentro, usar el botón **+** para crear presupuestos, clientes o cobros.

---

## Notas

- La base de datos usa `fallbackToDestructiveMigration`: si cambia la versión del esquema, los datos locales se borran y se vuelven a cargar los de ejemplo.
- En Android 7 a 9 los PDF se guardan en la carpeta de la app (`Android/data/com.example.presupuestariov2/files/Download/Presupuestario`), ya que escribir en Descargas requiere permisos en esas versiones.
- Las cuentas son locales al dispositivo: no hay sincronización con un servidor. El paquete `data/remote` queda preparado para incorporarla más adelante.
