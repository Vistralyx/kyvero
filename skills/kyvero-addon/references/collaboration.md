# Module collaboration

Choose a stable `mod_id:service_name`, a contract class and the supported major/minor pair. Publish within `FeatureModule.activate` with `scope.publishService(ServiceKey<T>, T)`. The major version must match exactly, and the published minor must be at least the requested minor. For an optional connection, use a JDK contract type or an independently supplied contract which is available even when the provider mod is absent.

The provider in KYVERO Preset publishes the current HUD offset with `IntSupplier` under `kyvero_preset:hud_offset` version 1.0. In your own add-on, after registering its module, declare the optional requirement using the same key. Resolve the service immediately before calling it, while on the client thread.

```java
import dev.kyvero.api.ServiceKey;
import dev.kyvero.api.ServiceRequirement;
import java.util.function.IntSupplier;
```

```java
// In the provider class:
private static final ServiceKey<IntSupplier> PRESET_OFFSET =
        new ServiceKey<>("kyvero_preset:hud_offset", 1, 0, IntSupplier.class);

// In registerModules, with descriptor already defined:
registry.register(descriptor, List.of(), (context, scope) -> {
    scope.onHud(hud -> {
        int offset = context.service(PRESET_OFFSET).map(IntSupplier::getAsInt).orElse(12);
        hud.text(12, offset + 12, "Extra status", 0xFFEDE9FF);
    });
});
registry.addServiceRequirement(descriptor.id(), ServiceRequirement.optional(PRESET_OFFSET));
```

`ServiceRequirement.required` keeps an opted-in consumer waiting for a compatible provider. Losing it closes the consumer's activation. A compatible offer can resume a consumer whose activation is still requested. Optional consumers remain active and refresh their fallback every time they use the service. Put delayed work and cleanup inside the appropriate activation lifetime. Keep the existing class-only service API for add-ons that already use it.

Two cooperating modules can use `scope.claimInput(Key)` or `scope.claimAction(String)` to arbitrate a shared resource. Check the returned boolean and take a safe fallback when it is false. During testing, inspect both modules in **Developer**, including the claim owner, availability and recent error entries. Open the diagnostics preview before copying its structured text to the local clipboard.
