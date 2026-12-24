import json
from dataset import ROOT, split, LABELS

data = json.loads((ROOT/'commands.json').read_text(encoding='utf8'))
groups = split(data)
for name, rows in groups.items():
    labels = {row['messages'][-1]['tool_calls'][0]['function']['arguments']['intent'] for row in rows}
    assert labels == set(LABELS)
    print(name,len(rows))
data['time'].append(' OPEN CAMERA  ')
try:
    split(data)
except ValueError:
    pass
else:
    raise AssertionError('duplicate leaked between groups')
from finetune import encode
class Fixture:
    def apply_chat_template(self,messages,tools,tokenize,add_generation_prompt):
        return 'prompt' if add_generation_prompt else 'promptanswer'
    def encode(self,s,add_special_tokens):
        return list(s.encode())
encoded=encode(groups['train'][0],Fixture())
assert encoded['labels']==[-100]*6+list(b'answer')
print('Synthetic prompt masking passed')
