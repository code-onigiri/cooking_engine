"""Generate the physical kitchen equipment data pack (Minecraft 1.21.1)."""
from pathlib import Path
import json

root = Path(__file__).parent / 'src/main/resources/data/cooking_engine'
materials = dict(I='iron_ingot', N='iron_nugget', C='copper_ingot', S='stick', B='bamboo',
                 T='string', F='furnace', K='brick', W='white_wool', A='smooth_stone',
                 Q='quartz', R='redstone', H='campfire', L='leather',
                 U='bucket', X='snow_block', Y='clay_ball', V='bowl', G='flint')
blocks = {
    'cutting_board': ['  S', 'PPP'],
    'stove': ['INI', 'CFC', 'ARA'],
    'small_frying_pan': ['IS', 'I '],
    'frying_pan': ['IIS', ' II'],
    'large_frying_pan': ['IIS', 'III'],
    'wok': ['I I', ' II', '  S'],
    'small_pot': ['N N', 'NIN'],
    'saucepan': ['I I', 'IIS'],
    'stockpot': ['N N', 'I I', 'III'],
    'large_pot': ['I I', 'INI', 'III'],
    'clay_pot': [' K ', 'YVY', 'KKK'],
    'steamer': ['BTB', 'BVB', 'BBB'],
    'griddle': ['III', 'N N'],
    'oven': ['KKK', 'IFI', 'KHK'],
    'rice_cooker': ['INI', 'IVI', 'CRC'],
    'sink': [' C ', 'IUI', 'PPP'],
    'fridge': ['III', 'NXI', 'IRI'],
    'rack': ['SPS', 'NTN', 'S S'],
    'cupboard': ['PPP', 'NSN', 'PVP'],
    'mixer': ['NIR', 'S I', 'IVI'],
    'pasta_machine': ['III', 'NIN', 'PSP'],
    'smokehouse': ['IKI', 'CHC', 'KKK'],
    'mill': ['  S', 'ANA', 'PPP'],
    'press': ['PIP', 'PAP', 'KVK'],
    'fermenter': ['PPP', 'KVK', 'KKK'],
    'batch_kettle': ['I I', 'IVI', 'KFK'],
    'smoke_oven': ['KIK', 'KFK', 'PHP'],
}
tools = {
    'serving_dish': ['KKK'],
    'santoku': ['II', 'NS'],
    'chef_knife': ['GG', ' S'],
    'deba': [' I', 'II', ' S'],
    'cleaver': ['II', 'II', ' S'],
    'bread_knife': ['NNI', '  S'],
    'peeler': ['NNN', 'N N', ' S '],
    'chopsticks_cook': ['B B', 'B B', 'N N'],
    'wooden_spatula': ['PP', 'PP', ' S'],
    'whisk': ['N N', ' N ', ' S '],
    'rubber_spatula': ['WL', ' S'],
    'rolling_pin': ['SPS', ' P '],
    'sushi_mat': ['BBB', 'TTT', 'BBB'],
    'cutter': [' N ', 'N N', ' N '],
    'mortar': ['A A', 'AVA'],
    'pestle': [' A', 'S '],
    'small_ladle': ['  S', ' S ', 'NN '],
    'ladle': ['  S', ' S ', 'IN '],
    'large_ladle': ['  S', ' S ', 'II '],
    'tongs': ['N N', 'I I', ' S '],
    'strainer': ['TTT', 'NNS'],
    'rice_paddle': [' P', 'PS'],
    'chopsticks': ['B B', 'B B'],
    'fork': ['NNN', ' N ', ' S '],
    'table_knife': ['NI', ' S'],
    'spoon': ['NN', ' S'],
    'measuring_spoon': ['NN', 'NC', ' S'],
    'measuring_cup': ['Q Q', 'QVN', 'QQQ'],
    'kitchen_scale': ['III', ' C ', 'NRN'],
    'kitchen_glove': [' LL', 'LLL', ' TT'],
    'ramen_spoon': ['QQ', ' Q'],
    'turner': ['INI', ' N ', ' S '],
}


def emit(path, value):
    (root / (path + '.json')).write_text(json.dumps(value, separators=(',', ':')) + '\n')


if __name__ == '__main__':
    shapes = set()
    for name, pattern in (blocks | tools).items():
        assert len({len(row) for row in pattern}) == 1
        shape = min(tuple(pattern), tuple(row[::-1] for row in pattern))
        assert shape not in shapes, name
        shapes.add(shape)
        key = {c: {'tag': 'minecraft:planks'} if c == 'P' else {'item': 'minecraft:' + materials[c]}
               for c in sorted(set(''.join(pattern)) - {' '})}
        item = 'cooking_engine:' + name
        emit('recipe/' + name, dict(type='minecraft:crafting_shaped', category='equipment',
                                    pattern=pattern, key=key, result=dict(id=item)))
        if name in blocks:
            emit('loot_table/blocks/' + name, dict(type='minecraft:block', pools=[dict(
                rolls=1, entries=[dict(type='minecraft:item', name=item)])]))
    emit('recipe/cookbook', dict(type='minecraft:crafting_shapeless', category='misc',
         ingredients=[{'item': 'minecraft:book'}, {'item': 'minecraft:carrot'}],
         result={'id': 'cooking_engine:cookbook'}))
    emit('advancement/equipment', dict(criteria={'started': dict(trigger='minecraft:inventory_changed',
         conditions={'items': [{'items': 'minecraft:crafting_table'}]})},
         rewards={'recipes': ['cooking_engine:' + n for n in blocks | tools] + ['cooking_engine:kitchen_table', 'cooking_engine:cookbook']}))
    wood = ['kitchen_table', 'cutting_board', 'steamer', 'rack', 'cupboard']
    metal = [name for name in blocks if name not in wood and name != 'clay_pot']
    target = root.parent / 'minecraft/tags/block/mineable'
    target.mkdir(parents=True, exist_ok=True)
    for tool, names in [('pickaxe', metal), ('axe', wood)]:
        (target / (tool + '.json')).write_text(json.dumps(
            {'replace': False, 'values': ['cooking_engine:' + n for n in names]},
            separators=(',', ':')) + '\n')
