"""Offline LoRA training entry point. Expects a local licensed FunctionGemma directory."""
import argparse
import json
from pathlib import Path
from dataset import ROOT, split

def encode(row, tokenizer):
    def render(messages, prompt):
        return tokenizer.apply_chat_template(messages, tools=row['tools'],
            tokenize=False, add_generation_prompt=prompt)
    prefix = render(row['messages'][:-1], True)
    transcript = render(row['messages'], False)
    if not transcript.startswith(prefix):
        raise ValueError('Unexpected chat template: cannot mask prompt safely')
    ids = tokenizer.encode(transcript, add_special_tokens=False)
    context = tokenizer.encode(prefix, add_special_tokens=False)
    if ids[:len(context)] != context or not len(context)<len(ids)<=1024:
        raise ValueError('Template token boundary or length mismatch')
    return {'input_ids':ids, 'attention_mask':[1]*len(ids),
            'labels':[-100]*len(context)+ids[len(context):]}

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('model',type=Path)
    parser.add_argument('output',type=Path)
    args = parser.parse_args()
    if not args.model.is_dir():
        parser.error('Provide a local FunctionGemma directory')
    if args.output.exists():
        parser.error('Use a fresh adapter directory')
    from transformers import AutoTokenizer, AutoModelForCausalLM, Trainer, TrainingArguments, DataCollatorForSeq2Seq
    from transformers import set_seed
    set_seed(17)
    from peft import LoraConfig, get_peft_model
    tokenizer = AutoTokenizer.from_pretrained(str(args.model),local_files_only=True)
    sets = split(json.loads((ROOT/'commands.json').read_text(encoding='utf8')))
    batches = {k:[encode(row,tokenizer) for row in rows] for k,rows in sets.items()}
    base = AutoModelForCausalLM.from_pretrained(str(args.model),local_files_only=True,use_safetensors=True)
    from evaluate_calls import evaluate_calls
    baseline = evaluate_calls(base,tokenizer,sets['validation'],encode)
    print('Base model',baseline['counts'])
    base.train()
    model = get_peft_model(base,LoraConfig(r=8,lora_alpha=16,lora_dropout=0.05,
        target_modules=['q_proj','v_proj'],task_type='CAUSAL_LM'))
    trainer = Trainer(model=model, args=TrainingArguments(output_dir=str(args.output),
        num_train_epochs=1,per_device_train_batch_size=1,per_device_eval_batch_size=1,
        gradient_accumulation_steps=4,learning_rate=0.0001,report_to='none',
        save_strategy='no',seed=17),train_dataset=batches['train'],eval_dataset=batches['validation'],
        data_collator=DataCollatorForSeq2Seq(tokenizer, label_pad_token_id=-100))
    trainer.train()
    print(trainer.evaluate())
    report = evaluate_calls(model,tokenizer,sets['validation'],encode)
    args.output.mkdir(parents=True,exist_ok=True)
    (args.output/'baseline.json').write_text(json.dumps(baseline,indent=2)+'\n')
    (args.output/'validation.json').write_text(json.dumps(report,indent=2)+'\n')
    print(report['counts'])
    model.save_pretrained(str(args.output))
    tokenizer.save_pretrained(str(args.output))

if __name__ == '__main__':
    main()
