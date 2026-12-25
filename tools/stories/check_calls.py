"""The stories call MCA: Quests and MCA by name, so a typo or a changed method would only show up in the game. This compares every call in the story
package with the add-ons' source code, or with their jars (then javap of Java 21 has to be on the path).

    python3 -I check_calls.py <MCA: Quests 2.0.6: source folder or jar> [MCA for 1.21.1: source folder or jar]
"""
import pathlib
import re
import subprocess
import sys

HERE = pathlib.Path(__file__).resolve().parent
OURS = HERE.parents[1] / 'src/main/java/dev/yucktheslime/tensurahearthwright/modules/roleplay/story'
# What our stand-ins answer, with the arguments they read by position.
FACES = {'api.PollingObjective': {'type': '', 'describe': '', 'required': '', 'current': 'ServerPlayer,ObjectiveProgress', 'isSatisfied': 'ServerPlayer,ObjectiveProgress',
                                  'poll': 'ServerPlayer,ActiveQuest,ObjectiveProgress', 'guidance': 'ServerPlayer,ActiveQuest,ObjectiveProgress,ServerLevel'},
         'quest.condition.QuestCondition': {'type': '', 'test': 'QuestContext', 'describe': ''},
         'api.QuestDialogueResolver': {'resolve': 'ServerPlayer,Entity,QuestDefinition,String,Component'}}
MCA = {'entity.VillagerEntityMCA': {'getResidency': ''}, 'entity.ai.Residency': {'getHomeVillage': ''},
       'server.world.data.Village': {'getId': '', 'getName': '', 'getCenter': '', 'isWithinBorder': 'BlockPos,int'}}


def strip(code):
    code = re.sub(r'/\*.*?\*/|//[^\n]*', '', code, flags=re.S)
    return re.sub(r'@\w+(?:\.\w+)*(?:\([^()]*\))?', '', code)


def simple(params):
    """'final java.util.Set<ResourceLocation> ids, int n' -> 'Set,int'"""
    while re.search(r'<[^<>]*>', params):
        params = re.sub(r'<[^<>]*>', '', params)
    return ','.join(p.replace('final ', ' ').split()[-2].split('.')[-1] for p in params.split(',') if p.strip())


def closing(code, at):
    depth = 0
    for i in range(at, len(code)):
        depth += (code[i] == '(') - (code[i] == ')')
        if depth == 0:
            return i
    return len(code)


class Type:
    def __init__(self, files, name):
        """name like state.ActiveQuest or narrative.graph.QuestGraphEngine$ChoiceResult"""
        outer, _, inner = name.partition('$')
        path = next((p for p in files if p.as_posix().endswith('/' + outer.replace('.', '/') + '.java')), None)
        self.code = strip(path.read_text(encoding='utf-8')) if path else None
        self.word = inner or outer.split('.')[-1]
        self.files = files
        if self.code is None:
            return
        head = re.search(rf'\b(public\s+)?(?:static\s+|final\s+|abstract\s+|sealed\s+)*(class|interface|record|enum)\s+{self.word}\b', self.code)
        if not head:
            self.code = None
            return
        self.public, self.sort = bool(head.group(1)), head.group(2)
        self.code = self.code[head.start():]

    def methods(self, name):
        """[(parameter types, public)] of every method with this name, inherited interface methods included"""
        found = []
        if self.sort == 'record':
            start = self.code.index('(')
            if re.search(rf'[\w>\]]\s+{name}\s*(?:,|$)', self.code[start + 1:closing(self.code, start)]):
                found.append(('', True))
        for m in re.finditer(rf'(?<=[\w>\]])\s+{name}\s*\(', self.code):
            end = closing(self.code, m.end() - 1)
            if not re.match(r'\s*(?:throws [\w\s,.]+)?[{;]', self.code[end + 1:]):
                continue  # a call, not a declaration
            line = self.code[max(self.code.rfind(c, 0, m.start()) for c in ';{}') + 1:m.start()]
            if re.search(r'\b(return|new|else)\b|=', line):
                continue
            found.append((simple(self.code[m.end():end]), self.sort == 'interface' or 'public' in line.split()))
        for parent in re.findall(r'\binterface\s+\w+\s+extends\s+([\w.]+)', self.code[:300]):
            path = next((p for p in self.files if p.stem == parent.split('.')[-1]), None)
            if path:
                upper = Type(self.files, '.'.join(path.with_suffix('').parts[-2:]))
                found += upper.methods(name)
        return found


class JarType:
    """The same, asked from a jar."""
    def __init__(self, jar, name):
        asked = subprocess.run(['javap', '-public', '-classpath', str(jar), jar.base + name], capture_output=True, text=True)
        self.code = asked.stdout if asked.returncode == 0 else None
        self.public = True
        self.jar = jar

    def methods(self, name):
        found = [(simple(', '.join(f'{p} x' for p in self.split(m.group(1)))), True) for m in re.finditer(rf' {name}\((.*)\)(?: throws .*)?;', self.code)]
        for parent in re.findall(r'interface \S+ extends ([\w.]+)', self.code):
            if parent.startswith(self.jar.base):
                found += JarType(self.jar, parent[len(self.jar.base):]).methods(name)
        return found

    @staticmethod
    def split(params):
        while re.search(r'<[^<>]*>', params):
            params = re.sub(r'<[^<>]*>', '', params)
        return [p.strip() for p in params.split(',') if p.strip()]


class Jar(type(pathlib.Path())):
    base = ''


def look(place, base):
    """Where to look a type up: the files of a source folder, or the jar."""
    if place.endswith('.jar'):
        jar = Jar(place)
        jar.base = base
        return jar
    return [p for p in pathlib.Path(place).rglob('*.java') if '/test/' not in p.as_posix() and '/gametest/' not in p.as_posix()]


def main():
    quests = look(sys.argv[1], 'dev.otectus.mcaquests.')
    problems, count = [], 0

    def want(files, type_name, method, params, where):
        nonlocal count
        count += 1
        t = JarType(files, type_name) if isinstance(files, Jar) else Type(files, type_name)
        if t.code is None:
            problems.append(f'{where}: there is no {type_name}')
        elif method and not t.public:
            problems.append(f'{where}: {type_name} is not public')
        elif method:
            all_of = t.methods(method)
            if (params, True) not in all_of:
                problems.append(f'{where}: {type_name}.{method}({params}) not found, there are {all_of or "none"}')

    for path in sorted(OURS.glob('*.java')):
        code = strip(path.read_text(encoding='utf-8'))
        known = dict(re.findall(r'(\w+)\s*=\s*(?:QuestsLink\.)?type\("([\w.$]+)"\)', code))  # Class<?> variables, used as parameter types
        for m in re.finditer(r'\btype\("([\w.$]+)"\)', code):
            want(quests, m.group(1), None, None, path.name)
        for m in re.finditer(r'\bcall\(\s*"([\w.$]+)",\s*"(\w+)"', code):
            args = [a.strip() for a in code[m.end():closing(code, code.index('(', m.start()))].split(',') if a.strip()]
            words = [a[:-6].split('.')[-1] if a.endswith('.class') else known[a].split('.')[-1] for a in args]
            want(quests, m.group(1), m.group(2), ','.join(words), path.name)
    for face, methods in FACES.items():
        for method, params in methods.items():
            want(quests, face, method, params, 'stand-in')
    if len(sys.argv) > 2:
        mca = look(sys.argv[2], 'net.conczin.mca.')
        for name, methods in MCA.items():
            for method, params in methods.items():
                want(mca, name, method, params, 'McaHome.java')
    for p in problems:
        print('PROBLEM', p)
    print(f'{count} calls and types compared, {len(problems)} problems')
    sys.exit(1 if problems else 0)


main()
