<p align="center">
  <img src="radiantenchants.png" width="320" alt="radiantenchants logo">
</p>

# RadiantEnchants

Motor de **encantamientos personalizados** para **Paper 1.21.4 → 26.x** (Java 21), parte de la suite Radiant:
encantamientos guardados en el `PersistentDataContainer`, rarezas, probabilidad y cooldown por encantamiento,
mesa de encantar, mesa de desencantar y panel de administración por GUI, libros y pergaminos, y
**compatibilidad directa con ítems de RadiantItems**.

- Paquete: `dev.privalo.enchants` · Licencia: MIT
- Dependencias opcionales (por reflexión o detección suave): **Vault**, **PlaceholderAPI**, **RadiantItems**.

## Instalación

1. Compila con `./build-local.sh` (o `mvn package`) y copia `target/RadiantEnchants-1.0.1.jar` a `plugins/`.
2. Arranca el servidor. Se crea:

```
plugins/RadiantEnchants/
├─ config.yml          ajustes, rarezas, libros, desencantado, RadiantItems, sonidos y mensajes
├─ enchants.yml        catálogo de encantamientos (235 de serie, ampliable)
├─ menus.yml           títulos, botones y textos de todas las GUIs
├─ data/players/       estadísticas por jugador (<uuid>.yml, guardado asíncrono)
└─ .last-version       última versión ejecutada (aviso de actualización en consola)
```

Al actualizar, las claves nuevas de `enchants.yml` y `menus.yml` se añaden solas sin tocar tus valores
(salvo dentro de `enchants:`, que es contenido tuyo: un encantamiento que borres no vuelve).

## Cómo funciona

- Cada ítem guarda sus encantamientos en `radiantenchants:enchants` (un contenedor `id → nivel`).
  El lore se genera con MiniMessage (`lore.format`) y el plugin solo reescribe **sus propias líneas**
  (las reconoce por un hash), así que el lore de RadiantItems u otros plugins nunca se pisa.
- Cada encantamiento tiene `chance` (+`chance-per-level`), `cooldown` por jugador, `conflicts`, `categories`,
  `obtainable`, costes y, opcionalmente, `conditions` (ver abajo).
- Las flechas copian los encantamientos del arco al dispararse; los tridentes lanzados usan su propio ítem.
- La minería modifica los drops en `BlockDropItemEvent`: respeta fortuna, toque de seda y drops de otros plugins.
  El veinminer y la excavación rompen los bloques extra con `Player#breakBlock`, así que las protecciones
  (WorldGuard, RadiantClaims…) se consultan bloque a bloque y la herramienta se desgasta normalmente.
- Las copias extra de drops (`MULTIPLY_DROPS`) nunca duplican un bloque colocado que se suelta a sí mismo
  (troncos, menas con toque de seda, caña…), ni un cultivo sin madurar, ni el inventario de un jugador muerto.

### Triggers

| Trigger | Cuándo | Ítems que cuentan |
|---|---|---|
| `ATTACK` | Golpe cuerpo a cuerpo | Mano principal |
| `PROJECTILE_HIT` | Flecha, virote o tridente impacta | Arco/ballesta que disparó, tridente lanzado |
| `DEFEND` | Un ser te golpea | Armadura + escudo si estás bloqueando |
| `HURT` | Cualquier daño (caída, fuego, explosión, proyectil…) | Armadura + escudo si estás bloqueando |
| `KILL` | Matas a un ser | Mano principal |
| `BLOCK_BREAK` | Rompes un bloque | Mano principal |
| `FISH` | Pescas algo | Caña (mano principal u off-hand) |
| `DURABILITY` | Un ítem va a perder durabilidad | Solo ese ítem |
| `FATAL` | Un golpe te mataría | Armadura |
| `PASSIVE` | Cada `effects.passive-interval` | Armadura y la herramienta/arma en mano |

`PASSIVE` y `DURABILITY` no muestran aviso en la action bar ni suenan al activarse.

### Efectos (`effect.type`)

Todos los parámetros numéricos aceptan `<parámetro>-per-level` y se pueden usar como placeholder en la descripción
cambiando guiones por guiones bajos (`max-hearts` → `%max_hearts%`), salvo los indicados entre paréntesis.

| Tipo | Triggers válidos | Parámetros |
|---|---|---|
| `HEAL_ON_HIT` | ATTACK, PROJECTILE_HIT | `percent`, `max-hearts` |
| `HEAL_ON_KILL` | KILL | `hearts`, `saturation` |
| `POTION_TARGET` | ATTACK, PROJECTILE_HIT, DEFEND | `potion`, `amplifier`, `duration` |
| `POTION_SELF` | ATTACK, PROJECTILE_HIT, DEFEND, HURT, KILL, BLOCK_BREAK, FISH, PASSIVE | `potion`, `amplifier`, `duration` |
| `LIGHTNING` | ATTACK, PROJECTILE_HIT, DEFEND | `damage` |
| `IGNITE` | ATTACK, PROJECTILE_HIT, DEFEND | `seconds` |
| `DAMAGE_BOOST` | ATTACK, PROJECTILE_HIT | `percent`, `below-health-percent` (`%below_health%`) |
| `DAMAGE_REDUCTION` | DEFEND, HURT | `percent` |
| `REFLECT` | DEFEND | `percent` |
| `TELEPATHY` | BLOCK_BREAK, KILL, FISH | `include-exp` |
| `AUTO_SMELT` | BLOCK_BREAK | `smelt-exp` |
| `VEINMINER` | BLOCK_BREAK | `max-blocks`, `blocks`, `require-sneak` (`%sneak%`) |
| `XP_MULTIPLIER` | BLOCK_BREAK, KILL, FISH | `multiplier` |
| `PHOENIX` | FATAL | `hearts`, `effects` |
| `KNOCKBACK` / `PULL` | ATTACK, PROJECTILE_HIT, DEFEND | `strength` (máx. 6), `lift`: empuja / atrae |
| `CHAIN` | ATTACK, PROJECTILE_HIT, DEFEND | `damage`, `radius` (máx. 16), `targets`, `hit-players`: daño que salta entre enemigos |
| `SHOCKWAVE` | ATTACK, PROJECTILE_HIT, DEFEND, HURT | `damage`, `radius`, `hit-players`: daño en área y empuje |
| `BLEED` | ATTACK, PROJECTILE_HIT, DEFEND | `damage`, `hits`, `interval` (`%total%`): daño en el tiempo |
| `FREEZE` | ATTACK, PROJECTILE_HIT, DEFEND | `seconds`: congelación (como la nieve polvo) |
| `XP_STEAL` | ATTACK, PROJECTILE_HIT, KILL | `points` (robados a jugadores), `mob-points` (generados al golpear mobs) |
| `HEAL` | ATTACK, PROJECTILE_HIT, DEFEND, HURT, KILL, BLOCK_BREAK, FISH, PASSIVE | `hearts` |
| `FEED` | ATTACK, KILL, BLOCK_BREAK, FISH, PASSIVE | `food`, `saturation` |
| `MAGNET` | PASSIVE, BLOCK_BREAK, KILL | `radius` (máx. 16), `orbs` |
| `REPAIR` | PASSIVE, BLOCK_BREAK, KILL, DEFEND | `durability`: repara el ítem que lleva el encantamiento |
| `DURABILITY_SAVE` | DURABILITY | sin parámetros: la probabilidad es `chance` |
| `MULTIPLY_DROPS` | BLOCK_BREAK, KILL, FISH | `copies` (máx. 8), `blocks` (opcional: solo esos bloques) |
| `REPLANT` | BLOCK_BREAK | sin parámetros: replanta cultivos maduros gastando una semilla del drop |
| `EXCAVATE` | BLOCK_BREAK | `radius` (máx. 3; `%size%` = 3x3, 5x5…): rompe un área en el plano que miras |

Si un valor con `-per-level` supera el máximo del efecto, se limita a ese máximo en lugar de invalidar la entrada.

### Condiciones (`conditions`)

Sección opcional que se comprueba antes de la probabilidad y el cooldown. Así un mismo efecto cubre muchos casos;
por ejemplo, `DAMAGE_REDUCTION` + `HURT` + `causes: [FALL]` es una protección contra caídas.

| Clave | Valores | Uso típico |
|---|---|---|
| `time` | `any`, `day`, `night` | bonus nocturno |
| `holder-below-health-percent` / `holder-above-health-percent` | 0-100 (`%holder_health%`, `%holder_min_health%`) | poca vida / vida llena |
| `target-below-health-percent` | 0-100 (`%target_health%`) | rematar objetivos heridos |
| `targets` | `PLAYER`, `MONSTER`, `ANIMAL`, `UNDEAD`, `ARTHROPOD`, `AQUATIC`, `BOSS` | +daño contra no-muertos |
| `critical`, `sneaking`, `in-water`, `gliding`, `blocking`, `raining` | `true` / `false` | golpe crítico, agachado, bajo el agua… |
| `dimensions` | `NORMAL`, `NETHER`, `THE_END` | solo en el Nether |
| `causes` | causas de daño de Bukkit (`FALL`, `FIRE`, `LAVA`, `PROJECTILE`, `BLOCK_EXPLOSION`…) | protecciones específicas |

### Catálogo de serie (`enchants.yml`): 235 encantamientos

Los 21 originales se mantienen sin cambios: `lifesteal`, `vampirism`, `lightning_strike`, `frost_slow`,
`blaze_edge`, `berserk`, `venom_arrow`, `storm_caller`, `telepathy`, `auto_smelt`, `veinminer`, `timber`,
`haste_aura`, `xp_boost`, `phoenix_save`, `guardian`, `spiked_armor`, `frost_guard`, `adrenaline`, `swiftness`
y `night_vision`. Se suman 214 nuevos.

| Rareza | Cantidad |
|---|---|
| Común | 64 |
| Raro | 88 |
| Épico | 52 |
| Legendario | 31 |

| Grupo (nuevos) | Ejemplos |
|---|---|
| Espadas y hachas (52) | `executioner`, `hemorrhage`, `voltaic_arc`, `chain_lightning`, `purifier`, `night_hunter`, `soul_harvest`, `plunderer` |
| Maza (5) y tridente (6) | `earthquake`, `shockburst`, `falcon_dive`, `tidal_wave`, `ocean_storm`, `harpoon` |
| Arcos y ballestas (25) | `explosive_arrow`, `ice_arrow`, `chain_arrow`, `hook_bolt`, `sniper`, `true_bolt`, `dragon_slayer` |
| Armadura: defensa (24) | `evasion`, `nova`, `static_discharge`, `last_bastion`, `gladiator`, `aegis`, `living_forge` |
| Armadura: daño ambiental (18) | `feather`, `seismic_landing`, `fireproof`, `blast_shield`, `arrow_ward`, `salamander`, `antidote` |
| Armadura y élitros: pasivos (20) | `gills`, `parachute`, `springs`, `vitality`, `steel_mending`, `magnetism`, `stealth`, `light_wings` |
| Escudo (10) | `mirror_shield`, `counter_bash`, `bulwark`, `repulsor`, `eternal_shield` |
| Herramientas (24) | `excavation`, `crater`, `earthmover`, `sower`, `bountiful_harvest`, `prospector`, `landslide`, `quarryman` |
| Caña de pescar (11) | `master_angler`, `abundant_net`, `telepathic_hook`, `sea_fortune`, `eternal_line` |
| Universales (3) | `indestructible`, `regenerating_steel`, `scholar` |
| Especiales y eventos (16) | `halloween_dread`, `winter_frost`, `new_year_fireworks`, `immortal`, `divine_wrath`, `lesser_phoenix`… |

Los 15 especiales con `obtainable: false` no aparecen en la mesa de encantar ni en la tienda de libros: se
entregan con `/enchantgive` o desde el panel de administración (eventos, recompensas, staff).

Para crear uno nuevo copia una entrada, cambia la clave (`a-z`, `0-9`, `_`) y usa `/enchants admin reload`.
Las descripciones admiten los valores del efecto y de las condiciones para cada nivel (`%percent%`, `%duration%`,
`%damage%`, `%holder_health%`…); `./validate-yaml.sh` avisa si usas uno que no existe para ese efecto.

## GUIs

| GUI | Cómo se abre | Qué hace |
|---|---|---|
| **Mesa de encantamientos** | `/enchants` o shift + clic derecho en `table.block` (mesa de encantar) | Lista los encantamientos (compatibles primero) con nivel actual → siguiente, probabilidad, cooldown y coste. **Clic izquierdo** aplica el siguiente nivel al ítem de tu mano; **clic derecho** compra un libro con éxito aleatorio. Filtro por rareza, recursos del jugador y acceso a libros y desencantado. |
| **Aplicar libros** | Botón de la mesa | Muestra tus libros personalizados; clic = aplicar al ítem de la mano tirando su % de éxito. También puedes **arrastrar el libro sobre el ítem** en el inventario. |
| **Desencantar** | `/disenchant` o shift + clic derecho en `disenchant.block` (afiladora) | Lista los encantamientos del ítem; clic = extraerlo a un libro consumiendo un libro vacío / pergamino (`disenchant.require`), con pérdida de niveles, reembolso parcial de XP y riesgo de romper el ítem configurables. |
| **Administración** | `/enchants admin` | Catálogo (dar libros, forzar nivel máximo, activar el efecto), inspector del ítem en mano (+1/-1 nivel, activar, eliminar, ids huérfanos), modo prueba (100 % y sin cooldowns), recarga, pergaminos y **opciones globales** editables en el juego (se guardan en `config.yml`). |

Todas las GUIs cancelan cualquier movimiento de ítems (shift, teclas numéricas, doble clic, arrastre, tolvas)
y ejecutan las acciones un tick después con antirrebote.

## Comandos y permisos

| Comando | Permiso | Descripción |
|---|---|---|
| `/enchants` | `radiantenchants.table` | Mesa de encantamientos |
| `/enchants list [tier]` · `info <id>` · `help` | `radiantenchants.use` | Catálogo y detalles |
| `/disenchant` | `radiantenchants.disenchant` | Mesa de desencantamiento |
| `/enchantgive <jugador> <id> [nivel] [éxito%]` | `radiantenchants.give` | Da un libro (también desde consola) |
| `/enchants admin` | `radiantenchants.admin` | Panel de administración |
| `/enchants admin give <jugador> <id> [nivel] [éxito%]` | `radiantenchants.admin` | Igual que `/enchantgive` |
| `/enchants admin apply <id> [nivel]` · `remove <id>` | `radiantenchants.admin` | Forzar / quitar en el ítem de la mano |
| `/enchants admin fire <id> [nivel]` · `test` | `radiantenchants.admin` | Activar un efecto / modo prueba |
| `/enchants admin inspect` · `options` · `reload` | `radiantenchants.admin` | Inspector, opciones, recarga |
| `/enchants admin scroll <jugador> [cantidad]` | `radiantenchants.admin` | Pergaminos de extracción |

Otros permisos: `radiantenchants.books` (arrastrar libros, por defecto todos) y, con
`limits.require-enchant-permission: true`, `radiantenchants.enchant.<id>` o `radiantenchants.enchant.*`.
Todo tiene tab-completion (subcomandos, jugadores, ids, niveles y, en `remove`, los ids del ítem en mano).

## RadiantItems

Si un ítem lleva la etiqueta `radiantitems:id`, se trata como cualquier otro según su material, con tres opciones:

```yaml
radiantitems:
  enabled: true            # false = los ítems de RadiantItems no aceptan encantamientos
  blacklist: [starter_wand]
  categories:
    varita_fuego: [SWORD, BOW]   # categorías propias para un ítem concreto
```

No hay dependencia de compilación ni de carga: funciona aunque RadiantItems se instale después.

## PlaceholderAPI

`%radiantenchants_applied%`, `_extracted%`, `_procs%`, `_books_success%`, `_books_failed%`, `_total%`,
`_test_mode%`, `_hand_count%`, `_hand_list%`, `_level_<id>%`, `_level_roman_<id>%`, `_has_<id>%`, `_cooldown_<id>%`.

## Vault

Los costes `money` de `enchants.yml` y `disenchant.money` se cobran solo si `economy.enabled: true` y hay un plugin
de economía enlazado. Sin Vault el plugin funciona igual cobrando solo niveles de XP. Los jugadores en creativo no pagan.

## Desarrollo

```bash
./build-local.sh      # Maven si existe; si no, javac contra ~/.m2 → target/RadiantEnchants-1.0.1.jar
./validate-yaml.sh    # valida config.yml, enchants.yml, menus.yml y plugin.yml sin servidor
```

El validador comprueba sintaxis, duraciones, materiales, rarezas, categorías, combinaciones trigger/efecto,
parámetros numéricos y sus límites, condiciones (`conditions`), pociones, sonidos, MiniMessage, placeholders de las
descripciones (del efecto y de las condiciones), conflictos, `obtainable` y que cada
clave usada en el código exista en los YAML.

## Novedades

### 1.0.1

- Prospector solo copia los drops de minerales; antes copiaba también los de otros bloques, como la piedra. El filtro
  `blocks` se añade solo a tu `enchants.yml` si conservas ese encantamiento.
- Los encantamientos de copia ya no duplican cultivos sin madurar ni caña, cactus y similares.
- `MULTIPLY_DROPS` acepta `blocks` para limitar en qué bloques actúa.

## Actualizaciones

**Control de versión local.** Al arrancar se compara la versión del jar con `plugins/RadiantEnchants/.last-version`
(la primera vez se crea con `1.0.1`). Si cambió, la consola muestra `versión anterior -> versión nueva`
(o `DOWNGRADE` si bajaste de versión), o un aviso de instalación inicial, y el archivo se actualiza.

**Update checker asíncrono.** Se ejecuta fuera del hilo principal al activar el plugin y en cada
`/enchants admin reload` (timeout de 5 s). Los errores de red, los 404 (repositorio sin releases todavía) y las
respuestas inválidas se ignoran en silencio: solo quedan en el log con nivel FINE, nunca con trazas.

```yaml
update-checker:
  enabled: true
  source: "github"            # "github" (GitHub Releases) o "spigot" (SpigotMC vía api.spiget.org)
  github-repo: "TTVPrivalo21/RadiantEnchants"
  spigot-author-url: "https://www.spigotmc.org/resources/authors/thekillerv2.1619961/"
  spigot-resource-id: 0       # 0 = buscar el recurso por nombre en la página de autor
  notify-admins-on-join: true # aviso clicable a quien tenga radiantenchants.admin
```

Si falta alguna clave en tu `config.yml`, se usa el valor por defecto incluido en el jar.
