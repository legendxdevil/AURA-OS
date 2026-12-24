"""Measure exact generated tool calls, including abstentions, without executing output."""
from collections import Counter
from dataset import LABELS

def evaluate_calls(model, tokenizer, validation, encode):
    import torch
    model.eval()
    stop = model.generation_config.eos_token_id
    stops = set(stop if isinstance(stop,list) else [stop])
    counts = Counter(total=0, correct=0, abstained=0, wrong_action=0, malformed=0)
    confusion = {label:Counter() for label in LABELS}
    with torch.inference_mode():
        for row in validation:
            expected = row['messages'][-1]['tool_calls'][0]['function']['arguments']['intent']
            options = {}
            prompt = None
            for label in LABELS:
                call = {'type':'function','function':{'name':'suggest_intent','arguments':{'intent':label}}}
                trial = dict(row,messages=row['messages'][:-1]+[{'role':'assistant','tool_calls':[call]}])
                data = encode(trial,tokenizer)
                prefix = [t for t,m in zip(data['input_ids'],data['labels']) if m == -100]
                if prompt is not None and prefix != prompt:
                    raise ValueError("Label leaked into prompt")
                prompt = prefix
                target = tuple(data['input_ids'][len(prefix):])
                # Some templates append a newline after the generation stop token.
                end = next((i+1 for i,t in enumerate(target) if t in stops),len(target))
                if tokenizer.decode(list(target[end:]),skip_special_tokens=True).strip():
                    raise ValueError("Stop token inside a tool call")
                target = target[:end]
                if target in options:
                    raise ValueError("Indistinguishable intent tokens")
                options[target] = label
            x = torch.tensor([prompt],device=model.device)
            tokens = model.generate(input_ids=x,attention_mask=torch.ones_like(x),do_sample=False,
                max_new_tokens=max(map(len,options))+4,pad_token_id=tokenizer.pad_token_id)
            actual = options.get(tuple(tokens[0,len(prompt):].tolist()),'malformed')
            confusion[expected][actual] += 1
            counts['total'] += 1
            if actual == expected:
                counts['correct'] += 1
            elif actual == 'clarify':
                counts['abstained'] += 1
            elif actual == 'malformed':
                counts['malformed'] += 1
            else:
                counts['wrong_action'] += 1
    return {'counts':dict(counts),'confusion':confusion}
