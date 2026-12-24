"""Export tool-calling samples locally. No network access or model download."""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).parent
LABELS = ('time','battery','display','saver','wifi','bluetooth','camera','store','clarify')
TOOL = {'type':'function','function':{
    'name':'suggest_intent','description':'Suggest one read or shortcut. Use clarify for unsafe, uncertain or compound requests.',
    'parameters':{'type':'object','properties':{'intent':{'type':'string','enum':list(LABELS)}},'required':['intent']}}}

def split(data):
    if set(data) != set(LABELS):
        raise ValueError('missing or unknown intent')
    seen = set()
    rows = {'train': [], 'validation': []}
    for label in LABELS:
        if len(data[label]) < 4:
            raise ValueError('too few samples')
        for idx, text in enumerate(data[label]):
            key = ' '.join(text.casefold().split())
            if not key or key in seen or len(text)>160:
                raise ValueError('empty, oversized or duplicate prompt')
            seen.add(key)
            rows['validation' if idx%4==3 else 'train'].append({
                'tools':[TOOL], 'messages':[
                {'role':'developer','content':'You are a model that can do function calling with the following functions'},
                {'role':'user','content':text},
                {'role':'assistant','tool_calls':[{'type':'function','function':{
                    'name':'suggest_intent','arguments':{'intent':label}}}]}]})
    return rows

if __name__ == '__main__':
    sets = split(json.loads((ROOT/'commands.json').read_text(encoding='utf8')))
    dest = Path(sys.argv[1])
    dest.mkdir(exist_ok=True,parents=True)
    for name,rows in sets.items():
        (dest/(name+'.jsonl')).write_text(''.join(json.dumps(row,ensure_ascii=False)+'\n' for row in rows),encoding='utf8')
        print(name, len(rows))
