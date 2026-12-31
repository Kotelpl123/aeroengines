"""Writes the data files that all follow one pattern: masses, loot tables, tags, recipes, sounds.json, item models.

Run from the project folder: python tools/gen_data.py
"""
import json, math, os, re, shutil

R = 'src/main/resources'
A = R + '/assets/aeroengines'
D = R + '/data/aeroengines'


def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write(json.dumps(obj, ensure_ascii=False, indent=2) + '\n')


def r5(x):
    return round(x, 5)


# ---- masses: kg, radius and length of the heavy part in metres (Sable counts in tonnes); see EngineSpec.massKg ----
ENGINES = {
    'boxer_engine': (122, .35, .84), 'inline_engine': (136, .30, 1.23), 'wankel_engine': (27.8, .17, .50),
    'rotary_engine': (155, .47, .75), 'radial_engine': (595, .66, 1.2), 'large_radial_engine': (1755, .68, 2.45),
    'v12_engine': (778, .42, 2.22), 'diesel_engine': (570, .45, 1.93), 'electric_engine': (22.9, .14, .40),
    'turboprop_engine': (150, .24, 1.59), 'turboshaft_engine': (152, .24, 1.17), 'turbojet_engine': (310, .26, 2.86),
    'fighter_turbofan_engine': (2270, .58, 5.16), 'turbofan_engine': (1966, .70, 2.36), 'large_turbofan_engine': (8762, 1.45, 4.9),
    'pulsejet_engine': (170, .22, 3.3), 'ramjet_engine': (800, .55, 2.9), 'solid_rocket_engine': (27, .13, .85),
    'small_rocket_engine': (35, .13, .9), 'large_rocket_engine': (790, .38, 2.9), 'heavy_rocket_engine': (8400, 1.1, 5.0),
    'hydrogen_rocket_engine': (160, .35, 1.2), 'large_hydrogen_rocket_engine': (3177, .75, 3.9), 'ion_engine': (95, .40, .30)}


GEARBOXES = {  # see GearboxSpec
    'manual_gearbox': (43, .17, .62), 'sequential_gearbox': (48, .18, .62), 'automatic_gearbox': (89, .20, .62), 'cvt_gearbox': (75, .21, .62),
    'planetary_gearbox': (58, .22, .60), 'bevel_gearbox': (14, .11, .42), 'rotor_gearbox': (72, .22, .55)}


def table(id, *components):
    w(f'{D}/loot_table/blocks/{id}.json', {'type': 'minecraft:block', 'pools': [{
        'rolls': 1,
        'entries': [{'type': 'minecraft:item', 'name': f'aeroengines:{id}', 'functions': [
            {'function': 'minecraft:copy_components', 'source': 'block_entity', 'include': list(components)}]}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


def weight(k):
    """How heavy an engine built on the bench is, compared with the catalogue: EngineBlock.WEIGHT, 0 to 12."""
    return .6 + .05 * k


for id, (m, r, l) in {**ENGINES, **GEARBOXES}.items():
    t = m / 1000
    ax, tr = max(t * r * r / 2, 1e-4), max(t * (3 * r * r + l * l) / 12, 1e-4)

    def inertia(facing, k):
        along = {'east': 0, 'west': 0, 'up': 1, 'down': 1}.get(facing, 2)
        return [r5(max((ax if i == along else tr) * k, 1e-4)) for i in range(3)]

    # one line for each state: Sable does not say which line wins when two of them fit
    w(f'{D}/physics_block_properties/{id}.json', {
        'selector': f'aeroengines:{id}',
        'properties': {'sable:mass': t, 'sable:volume': r5(math.pi * r * r * l * .45), 'sable:inertia': inertia('north', 1)},
        'overrides': {f'facing={f},{turn}weight={k}': {'sable:mass': r5(t * weight(k)), 'sable:inertia': inertia(f, weight(k))}
                      for f in ('north', 'south', 'east', 'west', 'up', 'down') for turn in ([f'turn={i},' for i in range(4)] if id == 'bevel_gearbox' else ['']) for k in range(13)}})
    table(id, 'aeroengines:engine_wear', 'aeroengines:engine_build', *(['aeroengines:gear_choice'] if id in GEARBOXES else []))

b = (.75, .69, 1.0)  # the battery: a box of 70 kg
t = .070
ix, iy, iz = (r5(t * (p * p + q * q) / 12) for p, q in ((b[1], b[2]), (b[0], b[2]), (b[0], b[1])))
w(f'{D}/physics_block_properties/aviation_battery.json', {
    'selector': 'aeroengines:aviation_battery',
    'properties': {'sable:mass': t, 'sable:volume': r5(b[0] * b[1] * b[2] * .3), 'sable:inertia': [ix, iy, iz]},
    'overrides': {f'facing={f}': {'sable:inertia': [iz, iy, ix]} for f in ('east', 'west')}})
table('aviation_battery', 'aeroengines:stored_energy')
w(f'{D}/physics_block_properties/assembly_table.json', {  # each of its two halves
    'selector': 'aeroengines:assembly_table', 'properties': {'sable:mass': .09, 'sable:volume': .2}})
w(f'{D}/loot_table/blocks/assembly_table.json', {'type': 'minecraft:block', 'pools': [{
    'rolls': 1,
    'entries': [{'type': 'minecraft:item', 'name': 'aeroengines:assembly_table'}],
    'conditions': [{'condition': 'minecraft:block_state_property', 'block': 'aeroengines:assembly_table', 'properties': {'half': 'main'}},
                   {'condition': 'minecraft:survives_explosion'}]}]})
w(f'{D}/physics_block_properties/engine_stand.json', {  # welded of square tube
    'selector': 'aeroengines:engine_stand', 'properties': {'sable:mass': .045, 'sable:volume': .1}})
w(f'{D}/loot_table/blocks/engine_stand.json', {'type': 'minecraft:block', 'pools': [{  # its bolts: see EngineStandBlock
    'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'aeroengines:engine_stand'}],
    'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
w(f'{D}/physics_block_properties/instrument_panel.json', {'selector': 'aeroengines:instrument_panel', 'properties': {'sable:mass': .009, 'sable:volume': .1}})
w(f'{D}/loot_table/blocks/instrument_panel.json', {'type': 'minecraft:block', 'pools': [{
    'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'aeroengines:instrument_panel'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
w(f'{D}/physics_block_properties/gear_lever.json', {'selector': 'aeroengines:gear_lever', 'properties': {'sable:mass': .004, 'sable:volume': .05}})
w(f'{D}/loot_table/blocks/gear_lever.json', {'type': 'minecraft:block', 'pools': [{
    'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'aeroengines:gear_lever'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
EXHAUST = {m[0].lower(): float(m[1]) for m in re.findall(  # what each piece weighs [kg]: see ExhaustPiece
    r'^    ([A-Z_]+)\(.*?(\d+)\)[,;]', open('src/main/java/com/aeroengines/sim/ExhaustPiece.java', encoding='utf-8').read(), re.M)}
for id, kg in EXHAUST.items():
    w(f'{D}/physics_block_properties/{id}.json', {'selector': f'aeroengines:{id}', 'properties': {'sable:mass': r5(kg / 1000), 'sable:volume': .04 if kg < 20 else .15}})
    pools = [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'aeroengines:{id}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]
    if id == 'exhaust_tube':
        pools.append({'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'aeroengines:exhaust_wrap'}],
                      'conditions': [{'condition': 'minecraft:block_state_property', 'block': 'aeroengines:exhaust_tube', 'properties': {'wrapped': 'true'}},
                                     {'condition': 'minecraft:survives_explosion'}]})
    w(f'{D}/loot_table/blocks/{id}.json', {'type': 'minecraft:block', 'pools': pools})
w(f'{R}/data/minecraft/tags/block/mineable/pickaxe.json', {'values': [f'aeroengines:{i}' for i in (*ENGINES, *GEARBOXES, 'aviation_battery', 'assembly_table', 'engine_stand', 'instrument_panel', 'gear_lever', *EXHAUST)]})

# ---- damage ----
w(f'{D}/damage_type/exhaust.json', {'message_id': 'aeroengines.exhaust', 'exhaustion': 0.1, 'scaling': 'when_caused_by_living_non_player', 'effects': 'burning'})
w(f'{D}/damage_type/intake.json', {'message_id': 'aeroengines.intake', 'exhaustion': 0.1, 'scaling': 'when_caused_by_living_non_player'})
w(f'{D}/damage_type/hot_exhaust.json', {'message_id': 'aeroengines.hot_exhaust', 'exhaustion': 0.1, 'scaling': 'never', 'effects': 'burning'})
w(f'{R}/data/minecraft/tags/damage_type/is_fire.json', {'values': ['aeroengines:exhaust', 'aeroengines:hot_exhaust']})


# ---- fluid tags ----
def own(*names):
    return [x for n in names for x in (f'aeroengines:{n}', f'aeroengines:flowing_{n}')]


def opt(*tags):
    return [{'id': x, 'required': False} for x in tags]


T = D + '/tags/fluid/'
w(T + 'piston_fuel.json', {'values': own('avgas') + opt('#c:gasoline', '#c:avgas')})
w(T + 'turbine_fuel.json', {'values': own('jet_fuel') + opt('#c:kerosene', '#c:jet_fuel', '#c:diesel', '#c:biodiesel')})
w(T + 'rocket_fuel.json', {'values': own('jet_fuel') + opt('#c:kerosene', '#c:rocket_fuel', '#rocketnautics:rocket_fuel')})
w(T + 'oxidizer.json', {'values': own('liquid_oxygen') + opt('#c:liquid_oxygen', '#c:oxygen', '#rocketnautics:oxidizer')})
w(T + 'hydrogen.json', {'values': own('liquid_hydrogen') + opt('#c:liquid_hydrogen', '#c:hydrogen')})
w(T + 'coolant.json', {'values': ['#minecraft:water']})
C = f'{R}/data/c/tags/fluid/'
w(C + 'gasoline.json', {'values': own('avgas')})
w(C + 'kerosene.json', {'values': own('jet_fuel')})
w(C + 'liquid_oxygen.json', {'values': own('liquid_oxygen')})
w(C + 'liquid_hydrogen.json', {'values': own('liquid_hydrogen')})
FLUIDS = ('avgas', 'jet_fuel', 'liquid_oxygen', 'liquid_hydrogen')
w(f'{R}/data/c/tags/item/buckets.json', {'values': [f'aeroengines:{f}_bucket' for f in FLUIDS]})


# ---- recipes ----
def I(i):
    return {'item': i}


def G(t):
    return {'tag': t}


K = {'I': G('c:plates/iron'), 'B': G('c:plates/brass'), 'O': G('c:plates/copper'), 'S': I('create:sturdy_sheet'), 'A': I('create:andesite_alloy'),
     'P': I('create:precision_mechanism'), 'E': I('create:electron_tube'), 'X': I('create:shaft'), 'G': I('create:large_cogwheel'), 'k': I('create:cogwheel'),
     'U': I('create:mechanical_pump'), 'F': I('create:fluid_pipe'), 'v': I('create:fluid_valve'), 'm': I('create:propeller'),
     'b': I('create:brass_casing'), 'a': I('create:andesite_casing'),
     'Y': I('aeroengines:cylinder'), 'V': I('aeroengines:valve_gear'), 'T': I('aeroengines:turbine_disc'), 'H': I('aeroengines:combustion_chamber'),
     'p': I('minecraft:piston'), 'i': G('c:ingots/iron'), 'n': G('c:nuggets/iron'), 'f': I('minecraft:flint_and_steel'), 'r': G('c:dyes/red'),
     'R': G('c:dusts/redstone'), 'C': G('c:ingots/copper'), 'g': I('minecraft:gunpowder'), 's': I('minecraft:sugar'), 'c': G('minecraft:coals'),
     'q': G('c:gems/quartz'), 'W': G('minecraft:planks')}


# other materials: their sheets are 1 to 6, their ingots 7 to 0
K.update({'1': G('c:plates/aluminum'), '2': G('c:plates/titanium'), '3': I('aeroengines:nickel_alloy_sheet'), '4': G('c:plates/magnesium'),
          '5': I('aeroengines:carbon_sheet'), '6': I('aeroengines:ceramic_sheet'), '7': G('c:ingots/aluminum'), '8': G('c:ingots/titanium'),
          '9': I('aeroengines:nickel_alloy_ingot'), '0': G('c:ingots/magnesium'),
          '|': G('c:rods/wooden'), 'w': G('minecraft:wool'), 'l': G('c:slime_balls'), 'Z': I('aeroengines:camshaft'), 'J': I('aeroengines:engine_computer'),
          'Q': I('aeroengines:turbopump'), 'L': I('minecraft:chain'), 't': I('aeroengines:exhaust_tube'), 'e': G('c:plates/gold'), 'd': G('c:strings'), 'h': G('c:glass_panes'), 'M': I('minecraft:bone_meal')})


def keys(pattern):
    return {k: K[k] for k in sorted({c for row in pattern for c in row if c != ' '})}


PATTERNS = {}


def shaped(id, pattern, count=1):
    PATTERNS[id] = pattern, count
    w(f'{D}/recipe/{id}.json', {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'key': keys(pattern), 'pattern': pattern,
                                'result': {'count': count, 'id': f'aeroengines:{id}'}})


shaped('cylinder', ['IAI', 'IpI', 'IAI'], 2)
shaped('crankshaft', ['Xi ', ' i ', ' iX'])
shaped('turbine_disc', ['BIB', 'IXI', 'BIB'])
shaped('combustion_chamber', ['OBO', 'B B', 'OfO'])
shaped('rocket_nozzle', [' O ', 'OSO', 'S S'])
shaped('repair_kit', ['IAI', 'iri'])
w(f'{D}/recipe/starter_cartridge.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
                                         'ingredients': [I('minecraft:paper'), I('minecraft:gunpowder'), I('minecraft:gunpowder'), G('c:plates/copper')],
                                         'result': {'count': 2, 'id': 'aeroengines:starter_cartridge'}})
shaped('propellant_grain', ['gcg', 'gsg', 'gcg'])
shaped('aviation_battery', ['ORO', 'CbC', 'qRq'])

# the bench, its tools, and what holds the parts
shaped('assembly_table', ['III', 'WaW', 'W W'])
shaped('torque_wrench', ['  k', ' i ', 'i  '])
shaped('engine_spanner', ['i i', ' i ', ' i '])
shaped('screwdriver', ['n', 'i', '|'])
shaped('impact_driver', [' BR', 'iPB', '  i'])
shaped('oil_can', ['n ', 'OO', 'OO'])
w(f'{D}/recipe/oil_can_refill.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc',  # pressed oil
                                      'ingredients': [I('aeroengines:oil_can')] + 4 * [G('c:seeds')], 'result': {'count': 1, 'id': 'aeroengines:oil_can'}})
shaped('engine_screw', ['n', 'n'], 8)
shaped('engine_bolt', ['I', 'i'], 16)
shaped('engine_stud', ['nin'], 12)
shaped('engine_crane', ['iiL', 'iU ', 'III'])
shaped('engine_stand', ['III', 'lAl', 'I I'], 2)
shaped('piston_ring', ['nnn', 'n n', 'nnn'], 8)
w(f'{D}/recipe/gasket.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
                              'ingredients': [I('minecraft:paper'), G('c:plates/copper')], 'result': {'count': 8, 'id': 'aeroengines:gasket'}})

# oil, and what puts out a fire
def shapeless(id, ingredients, out):
    w(f'{D}/recipe/{id}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'ingredients': ingredients, 'result': {'count': 1, 'id': f'aeroengines:{out}'}})


shaped('empty_canister', [' nI', 'I I', 'III'], 2)
shapeless('oil_canister', [I('aeroengines:empty_canister')] + 8 * [G('c:seeds')], 'oil_canister')
shapeless('oil_canister_cleaned', [I('aeroengines:used_oil_canister'), I('minecraft:charcoal'), I('minecraft:charcoal'), I('minecraft:paper')], 'oil_canister')  # filtered
shaped('fire_extinguisher', [' v ', 'IMI', 'IrI'])
shapeless('fire_extinguisher_refill', [I('aeroengines:fire_extinguisher'), I('minecraft:bone_meal'), I('minecraft:bone_meal'), I('minecraft:gunpowder')], 'fire_extinguisher')
w(f'{R}/data/neoforge/data_maps/item/furnace_fuels.json', {'values': {'aeroengines:used_oil_canister': {'burn_time': 6400}}})
shaped('instrument_panel', ['hhh', 'EPE', 'IRI'])

# exhaust pipes and what goes into them
shaped('exhaust_tube', ['IiI', 'I I', 'IiI'], 8)
shaped('straight_muffler', ['III', 'twt', 'III'])
shaped('chamber_muffler', ['SwS', 'tIt', 'SwS'])
shaped('catalytic_converter', ['IeI', 'tqt', 'IeI'])
shaped('flame_damper', ['i i', 'ItI', 'i i'])
shaped('exhaust_heater', ['OOO', 'CtC', 'III'])
shaped('exhaust_tip', ['I I', 'ItI'])
shaped('rain_flap', ['iI', 't '])
shaped('exhaust_wrap', ['dhd', 'hdh', 'dhd'], 8)

# what is put together on it
shaped('crankcase', ['IAI', 'A A', 'IAI'])
shaped('camshaft', ['nXn'])
shaped('engine_piston', ['III', ' i ', ' i '], 2)
shaped('valve_gear', ['nIn', ' X '], 2)
shaped('cylinder_block', ['YYY', 'IAI', 'III'])
shaped('cylinder_head', ['VIV', 'IAI'])
shaped('oil_sump', ['I I', 'III'])
shaped('wankel_rotor', [' i ', 'iXi', 'III'])
shaped('rotor_housing', ['AIA', 'I I', 'AIA'], 3)
shaped('magneto', ['CRC', 'IXI'])
shaped('spark_plug', ['B', 'q', 'n'], 4)
shaped('carburetor', ['OvO', 'IFI'])
shaped('intake_pipe', ['IFI'], 4)
shaped('exhaust_pipe', ['iFi'], 4)
shaped('supercharger', ['IBI', 'kmk', 'IBI'])
shaped('cooler', ['OOO', 'IFI', 'OOO'])
shaped('reduction_gear', ['IBI', 'kGk', 'IBI'])
shaped('accessory_case', ['IkI', 'kAk', 'IkI'])
shaped('engine_pump', ['IUI'])
shaped('electric_starter', ['OCO', 'RXk', 'OCO'])
shaped('engine_computer', ['BEB', 'RPR', 'BEB'])
shaped('pipe_set', ['FO ', 'OFO', ' OF'], 2)
shaped('engine_mount', ['i i', ' A ', 'i i'])
shaped('engine_shaft', ['XiX'])
shaped('bearing', ['nIn', 'n n', 'nIn'], 2)
shaped('compressor_disc', ['III', 'IXI', 'III'], 2)
shaped('fuel_injector', ['nFn', ' O '], 4)
shaped('igniter', ['BfB', ' q '], 2)
shaped('engine_casing', ['ISI', 'I I', 'ISI'], 2)
shaped('air_intake', ['BIB', 'I I', 'BIB'])
shaped('fan_blade', ['I', 'S', 'i'], 4)
shaped('nose_cone', [' I ', 'III'])
shaped('cowl_panel', ['III', 'A A'], 2)
shaped('afterburner', ['SOS', 'fHf', 'S S'])
shaped('flame_holder', [' i ', 'iBi', ' i '], 2)
shaped('jet_nozzle', ['SIS', 'I I', 'S S'])
shaped('reed_valve', ['nIn', 'nIn'], 4)
shaped('injector_plate', ['OOO', 'FFF', 'SSS'])
shaped('turbopump', ['BUB', 'TPT', 'BUB'])
shaped('gas_generator', ['SFS', ' H ', 'SfS'])
shaped('propellant_valve', ['OvO', 'IEI'])
shaped('gimbal', [' S ', 'iAi', ' S '])
shaped('hydraulic_actuator', ['I', 'p', 'i'], 2)
shaped('motor_case', ['SIS', 'S S', 'SIS'])
shaped('stator_coil', ['CCC', 'iii', 'CCC'], 4)
shaped('magnet_rotor', ['RiR', 'iXi', 'RiR'])
shaped('discharge_channel', ['qOq', 'O O', 'qOq'])
shaped('cathode', ['qEq', ' B '])

# and what gearboxes are made of; their cases are cast in aluminium
shaped('gearbox_case', ['1A1', '1 1', '1A1'], 2)
shaped('gear_shaft', ['X', 'i', 'X'])
shaped('shaft_coupling', [' B ', 'BXB', ' i '], 2)
shaped('gear_set', ['iki', 'kGk', 'iki'], 2)
shaped('synchroniser', ['BnB', 'nkn', 'BnB'], 2)
shaped('dog_ring', ['nin', 'iki', 'nin'], 2)
shaped('shift_fork', [' i ', 'iBi', 'n n'], 2)
shaped('selector_barrel', ['nkn', 'IXI', 'nkn'])
shaped('clutch_disc', ['OnO', 'nXn', 'OnO'], 2)
shaped('flywheel', ['iIi', 'IGI', 'iIi'])
shaped('planetary_set', [' k ', 'kGk', ' k '])
shaped('bevel_gears', ['G ', 'ik'])
shaped('torque_converter', ['ImI', 'mXm', 'ImI'])
shaped('valve_body', ['IvI', 'vEv', 'IvI'])
shaped('variator', ['IIi', 'XXX', 'iII'])
shaped('push_belt', ['nLn', 'L L', 'nLn'])
shaped('gear_lever', [' i ', ' l ', 'IAI'])
shaped('shift_rod', ['n  ', ' i ', '  n'], 2)
shaped('shift_cable', ['lnl', 'LnL', 'lnl'], 16)


# ---- the same parts of other materials: which letters of the pattern are replaced ----
SHEETS = {'ALUMINIUM': '1', 'TITANIUM': '2', 'NICKEL': '3', 'MAGNESIUM': '4', 'CARBON': '5', 'CERAMIC': '6', 'COPPER': 'O', 'STEEL': 'I'}
BARS = {**SHEETS, 'ALUMINIUM': '7', 'TITANIUM': '8', 'NICKEL': '9', 'MAGNESIUM': '0', 'COPPER': 'C', 'STEEL': 'i'}
REPLACED = dict(engine_piston='I', cylinder='I', cylinder_block='I', cylinder_head='I', crankcase='I', crankshaft='i', wankel_rotor='I', rotor_housing='I',
                exhaust_pipe='i', engine_shaft='i', compressor_disc='I', turbine_disc='I', combustion_chamber='B', engine_casing='I', fan_blade='IS',
                air_intake='I', cowl_panel='I', afterburner='S', jet_nozzle='I', flame_holder='i', reed_valve='I', rocket_nozzle='S', motor_case='S',
                stator_coil='C', gear_set='i', gearbox_case='1', clutch_disc='O')
ROLES = {m[0].lower(): re.findall(r'[A-Z]{4,}', m[1]) for m in re.findall(
    r'^    ([A-Z_]+)\((?:[A-Z]+, )?new Weights\(\).*\), ([A-Z, ]+)\)[,;]', open('src/main/java/com/aeroengines/sim/PartRole.java', encoding='utf-8').read(), re.M)}
assert ROLES.keys() == REPLACED.keys(), ROLES.keys() ^ REPLACED.keys()
shutil.rmtree(f'{D}/recipe/material', ignore_errors=True)
for part, others in ROLES.items():
    pattern, count = PATTERNS[part]
    for material in others:
        rows = [''.join((SHEETS if c in 'ISB1O' else BARS)[material] if c in REPLACED[part] else c for c in row) for row in pattern]
        w(f'{D}/recipe/material/{part}_{material.lower()}.json', {
            'type': 'minecraft:crafting_shaped', 'category': 'misc', 'group': f'aeroengines:{part}', 'key': keys(rows), 'pattern': rows,
            'result': {'count': count, 'id': f'aeroengines:{part}', 'components': {'aeroengines:material': material.lower()}}})

# ---- upgrades ----
UPGRADES = dict(
    turbocharger=['3T3', ' X ', '1m1'], intercooler=['111', 'FFF', '111'], water_injection=[' v ', 'OUO', 'FFF'], racing_camshaft=['8Z8'],
    oil_cooler=['OFO', '1F1', 'OFO'], electronic_ignition=['RER', 'BPB', 'CqC'], digital_control=['EPE', 'RJR', 'EPE'], blade_cooling=['F3F', '3T3', 'F3F'],
    chevron_nozzle=['S2S', '2 2', '2 2'], nozzle_extension=['2 2', '5 5', '2 2'], turbopump_boost=['3Q3', '8X8'], power_inverter=['CEC', 'RPR', '1B1'],
    vibration_damper=['SlS', 'lSl', 'SlS'], air_filter=['IwI', 'www', 'IwI'], lightening_kit=['252', '4 4'])
for id, pattern in UPGRADES.items():
    shaped(id, pattern)


def assemblies():
    """The order of work on the bench, from assembly.txt: {engine: [a step of its recipe, ...]}."""
    engines, steps = {}, None
    for line in open('tools/assembly.txt', encoding='utf-8'):
        if not line.strip() or line.startswith('#'):
            continue
        if line[0] != ' ':
            steps = engines.setdefault(line.strip(), [])
            continue
        parts, item, places, fasteners, *rest = line.split()
        places, _, each = places.partition('x')
        kind, _, count = fasteners.partition('*')
        step = {'parts': parts.split('+'), 'ingredient': I(f'aeroengines:{item}')}
        if int(places) > 1:
            step['places'] = int(places)
        if each and int(each) > 1:
            step['each'] = int(each)
        before = [I(f'aeroengines:{x}') for x in rest if x != 'oil']
        if before:
            step['before'] = before
        if 'oil' in rest:
            step['oil'] = True
        if kind != '-':
            step.update(fastener=kind, fasteners=int(count))
        steps.append(step)
    return engines


ASSEMBLIES = assemblies()
assert ASSEMBLIES.keys() == ENGINES.keys() | GEARBOXES.keys(), ASSEMBLIES.keys() ^ (ENGINES.keys() | GEARBOXES.keys())
for id, steps in ASSEMBLIES.items():
    w(f'{D}/recipe/engine_assembly/{id}.json', {'type': 'aeroengines:engine_assembly', 'steps': steps, 'result': {'count': 1, 'id': f'aeroengines:{id}'}})
PARTS = sorted({s['ingredient']['item'].split(':')[1] for steps in ASSEMBLIES.values() for s in steps})


def F(f, a):
    return {'type': 'neoforge:single', 'amount': a, 'fluid': f}


def mix(id, ingredients, amount, out, heat=None):
    o = {'type': 'create:mixing'}
    if heat:
        o['heat_requirement'] = heat
    result = {'amount': amount, 'id': f'aeroengines:{out}'} if amount else {'id': f'aeroengines:{out}'}
    o.update(ingredients=ingredients, results=[result])
    w(f'{D}/recipe/mixing/{id}.json', o)


mix('jet_fuel', [G('minecraft:coals'), F('minecraft:water', 250)], 250, 'jet_fuel', 'heated')
mix('avgas', [I('minecraft:sugar'), F('aeroengines:jet_fuel', 250)], 250, 'avgas', 'heated')
mix('liquid_oxygen_from_ice', [I('minecraft:ice')], 100, 'liquid_oxygen')
mix('liquid_oxygen_from_packed_ice', [I('minecraft:packed_ice')], 900, 'liquid_oxygen')
# steam over red-hot iron leaves its oxygen in the rust: how hydrogen was made for airships
mix('liquid_hydrogen', [G('c:nuggets/iron'), F('minecraft:water', 500)], 500, 'liquid_hydrogen', 'superheated')
# xenon is what is left when a lot of liquid air has boiled away
mix('xenon_bottle', [G('c:plates/iron'), G('c:plates/iron'), G('c:plates/copper'), F('aeroengines:liquid_oxygen', 1000)], 0, 'xenon_bottle')



# ---- other materials ----
def create(kind, id, ingredients, out, count=1, heat=None):
    o = {'type': f'create:{kind}'}
    if heat:
        o['heat_requirement'] = heat
    o.update(ingredients=ingredients, results=[{'id': f'aeroengines:{out}', **({'count': count} if count > 1 else {})}])
    w(f'{D}/recipe/{kind}/{id}.json', o)


COAL = G('minecraft:coals')
create('mixing', 'magnesium_ingot', [I('minecraft:bone_meal'), I('minecraft:bone_meal'), COAL, F('minecraft:water', 250)], 'magnesium_ingot', 1, 'heated')
create('mixing', 'aluminium_ingot', 4 * [I('minecraft:clay_ball')] + [COAL], 'aluminium_ingot', 1, 'heated')
# as in Kroll's process: magnesium takes what titanium was bound to
create('mixing', 'titanium_ingot', 4 * [I('minecraft:red_sand')] + [G('c:ingots/magnesium'), COAL], 'titanium_ingot', 2, 'superheated')
create('mixing', 'nickel_alloy_ingot', [I('minecraft:blackstone'), I('minecraft:blackstone'), G('c:ingots/iron'), G('c:gems/quartz')], 'nickel_alloy_ingot', 2, 'superheated')
create('compacting', 'carbon_sheet', [COAL, COAL, *3 * [G('c:strings')], G('c:slime_balls')], 'carbon_sheet', 2, 'heated')
create('compacting', 'ceramic_sheet', [G('c:gems/quartz'), G('c:gems/quartz'), COAL, COAL, I('minecraft:clay_ball')], 'ceramic_sheet', 2, 'superheated')
METALS = {'aluminium': ['aluminum', 'aluminium'], 'titanium': ['titanium'], 'nickel_alloy': ['nickel_alloy'], 'magnesium': ['magnesium']}
N = f'{R}/data/c/tags/item/'
for metal, tags in METALS.items():
    create('pressing', f'{metal}_ingot', [I('aeroengines:nickel_alloy_ingot') if metal == 'nickel_alloy' else G(f'c:ingots/{tags[0]}')], f'{metal}_sheet')
    for tag in tags:
        w(f'{N}ingots/{tag}.json', {'values': [f'aeroengines:{metal}_ingot']})
        w(f'{N}plates/{tag}.json', {'values': [f'aeroengines:{metal}_sheet']})
w(N + 'ingots.json', {'values': [f'#c:ingots/{t}' for tags in METALS.values() for t in tags]})
w(N + 'plates.json', {'values': [f'#c:plates/{t}' for tags in METALS.values() for t in tags]})
w(f'{D}/tags/item/used_once.json', {'values': ['aeroengines:gasket', 'aeroengines:piston_ring']})

# ---- simple assets ----
SHEET_ITEMS = [f'{m}_{x}' for m in METALS for x in ('ingot', 'sheet')] + ['carbon_sheet', 'ceramic_sheet']
for it in (*PARTS, 'starter_cartridge', 'repair_kit', 'propellant_grain', 'xenon_bottle', 'engine_screw', 'engine_bolt', 'engine_stud', 'gasket',
           'piston_ring', 'exhaust_wrap', 'shift_rod', 'shift_cable', 'oil_canister', 'empty_canister', 'used_oil_canister', *SHEET_ITEMS, *UPGRADES):
    w(f'{A}/models/item/{it}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'aeroengines:item/{it}'}})
for it in ('screwdriver', 'engine_spanner', 'torque_wrench', 'impact_driver', 'oil_can', 'fire_extinguisher'):
    w(f'{A}/models/item/{it}.json', {'parent': 'minecraft:item/handheld', 'textures': {'layer0': f'aeroengines:item/{it}'}})
for f in FLUIDS:
    w(f'{A}/models/item/{f}_bucket.json', {'parent': 'neoforge:item/bucket', 'loader': 'neoforge:fluid_container', 'fluid': f'aeroengines:{f}'})
    w(f'{A}/models/block/{f}.json', {'textures': {'particle': 'minecraft:block/water_still'}})
    w(f'{A}/blockstates/{f}.json', {'variants': {'': {'model': f'aeroengines:block/{f}'}}})

# ---- sounds: how far each can be heard [blocks], and what the subtitle says ----
SOUNDS = {}


def sound(name, far, subtitle):
    SOUNDS[name] = {'subtitle': f'subtitles.aeroengines.{subtitle}', 'sounds': [{'name': f'aeroengines:{name}', 'attenuation_distance': far}]}


for name, far in dict(boxer=48, inline=48, wankel=40, rotary=56, radial=64, large_radial=88, v12=72, diesel=64).items():
    # the harder it works, the further it carries
    for rev, part in enumerate((0.62, 0.70, 0.80, 0.90, 1.0, 1.12), 1):
        sound(f'{name}_rev{rev}', round(far * part), 'piston')
        sound(f'{name}_rev{rev}_muffled', round(far * part / 2), 'piston')
    sound(name + '_start', far * 3 // 4, 'ignition')
    sound(name + '_stop', far * 2 // 3, 'flameout')
for rev, far in enumerate((14, 18, 22, 27, 32), 1):
    sound(f'electric_rev{rev}', far, 'electric')
for name, whine, power in (('turboprop', 56, 80), ('turboshaft', 56, 72)):
    sound(name + '_whine', whine, 'turbine')
    for part, far in ('low', power * 2 // 3), ('power', power):
        sound(f'{name}_{part}', far, 'turbine')
        sound(f'{name}_{part}_muffled', far // 2, 'turbine')
for name, whine, roar in (('turbojet', 64, 128), ('fighter_turbofan', 72, 160), ('turbofan', 80, 112), ('large_turbofan', 88, 128)):
    sound(name + '_whine', whine, 'turbine')
    sound(name + '_low', roar // 2, 'jet')
    sound(name + '_roar', roar, 'jet')
for name, far in ('turbofan', 88), ('large_turbofan', 104):
    sound(name + '_buzz', far, 'turbine')
for name, far in ('turbojet', 176), ('fighter_turbofan', 208):
    sound(name + '_burner', far, 'afterburner')
sound('pulsejet_roar', 144, 'pulsejet')
sound('ramjet_roar', 128, 'jet')
for name, far in dict(solid_rocket=112, small_rocket=128, large_rocket=176, heavy_rocket=256, hydrogen_rocket=128, large_hydrogen_rocket=208).items():
    sound(name + '_roar', far, 'rocket')
sound('ion_hum', 16, 'ion')
for name, far in dict(starter_electric=24, starter_inertia=32, starter_air=32, starter_pneumatic=32, starter_hand=16).items():
    sound(name, far, 'starter')
sound('contactor', 16, 'contactor')
for name, far in dict(ignition_turbine=48, ignition_burner=80, ignition_rocket=128).items():
    sound(name, far, 'ignition')
sound('afterburner', 128, 'afterburner')
for k in range(1, 4):
    sound(f'backfire_{k}', 72, 'backfire')
    sound(f'misfire_{k}', 40, 'misfire')
sound('flameout', 48, 'flameout')
sound('failure', 96, 'failure')
for k in 1, 2:
    sound(f'surge_{k}', 144, 'surge')
sound('ingestion', 64, 'ingestion')
sound('engine_fire', 48, 'fire')
for name, far in dict(helical=36, straight=44, belt=24).items():
    sound(f'gear_whine_{name}', far, 'gearbox')
for name, far in dict(shift=16, dog=24, valve=14).items():
    sound(f'gear_{name}', far, 'gear_shift')
sound('gear_grind', 28, 'gear_grind')
sound('gear_break', 64, 'gear_break')
w(f'{A}/sounds.json', SOUNDS)
