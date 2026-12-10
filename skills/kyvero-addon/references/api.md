# KYVERO API 0.1.1

The Java package is `dev.kyvero.api`. All calls from `FeatureModule` and its managed callbacks run on the Minecraft client thread. `ModuleScope.execute` can receive submissions from other threads.

| API | Use |
| --- | --- |
| `ModuleProvider.registerModules(ModuleRegistry registry)` | The Fabric entrypoint `kyvero:module_provider` opens registration for this call. `ModuleProvider.apiVersion()` defaults to `0.1.1`. Existing 0.1.0 providers still work against Core 0.1.1. |
| `new ModuleDescriptor(id, name, description, author, version, icon, category, tags)` | Stable `mod_id:module_name`, `Label` arguments for the name and description, a resource identifier string for the icon, category string and `List<String>` of search tags. |
| `registry.register(descriptor, List<Setting<?>>, feature)` | Register every setting with the module. One provider may register several distinct modules. |
| `registry.find(id)`, `registry.state(id)`, `registry.isActive(id)` | Read registered metadata and state. A Mixin should call `isActive` immediately before modifying gameplay. |
| `FeatureModule.activate(context, scope)`, `deactivate(context)` | Activation gets a fresh scope; `deactivate` is optional. A lambda can implement activation. Clean up any external state, including partially started work, through `scope.onClose`. |
| `ModuleContext.get(setting)`, `.theme()`, `.german()`, `.hasWorld()` | Access typed values, ARGB theme colors, selected language and world availability. |
| `ModuleContext.notify(Label)`, `.log(String)` | Local notification and logging. Use `Label.of("English", "Deutsch")` for user-facing copy. |
| `ModuleScope.onTick`, `.onWorldChange`, `.onHud`, `.onFunctionKey` | Register callbacks for this activation. `onWorldChange` takes a `Consumer<Boolean>` and the HUD callback receives a `Hud` in Minecraft GUI units. A function key is a registered `Setting<Key>`. |
| `ModuleScope.onClose`, `.schedule(Duration, Runnable)`, `.execute(Runnable)` | Cleanup, cancellable delayed client-thread work and client-thread delivery of background results. Scope closure invalidates scheduled and queued work. |
| `new EventKey<T>(id, payloadType)`, `scope.onEvent(event, callback)`, `context.emit(event, payload)` | Typed client-thread events delivered to active subscribers. Namespace the event ID. |
| `scope.publishService(Class<T>, service)`, `context.service(Class<T>)` | Publish an activation-bound service. Look it up when used and handle an empty `Optional<T>` after its provider stops. |
| `new ServiceKey<T>(id, major, minor, contract)`, `scope.publishService(key, service)`, `context.service(key)` | Publish or resolve a namespaced, typed and versioned service on the client thread. |
| `registry.addServiceRequirement(moduleId, ServiceRequirement.required(key))`, `.optional(key)` | Declare dependencies during provider registration. Handle an absent optional service with a safe fallback. |
| `scope.claimInput(Key)`, `scope.claimAction(String)` | Return whether this activation owns the cooperative resource. Choose a fallback when a competing activation owns it. [Examples and compatibility](collaboration.md) |
| `registry.addSettingsWidget(moduleId, widget)` | Attach a custom settings action after `register` in the same provider call. `new SettingsWidget(id, label, description, action, callback)` takes a `Consumer<ModuleContext>` that runs only for an active module. |

The `Setting` factories are `bool`, `integer`, `decimal`, `choice`, `text`, `color` and `key`. They take a stable ID, a `Label`, a default and applicable limits or choices. `presentation(group, help)`, `visibleWhen(values -> ...)` and `validateWith(value -> ...)` return new definitions. Assign the returned setting and use the same definition in `register` and `get`. Keep visibility and validation predicates inexpensive and pure. Colors are packed ARGB integers. Bindings use portable IDs such as `Key.of("keyboard:h")` or `Key.NONE`. A function key is handled by KYVERO while its module is active. The module management key is stored independently.

`Hud.text(x, y, text, argb)` only applies during that HUD callback. Keep Minecraft, screen and HUD objects out of stored state. Treat a world change or disconnect as an opportunity to release world-scoped references. Persist known settings through the typed API and keep additional transient state inside the activation lifetime.
