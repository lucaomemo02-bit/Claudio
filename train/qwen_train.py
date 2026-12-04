"""Ajuste fino (LoRA) do Qwen2.5-0.5B-Instruct com os exemplos de data/*.txt. Roda em CPU (GitHub Actions)."""
import glob, os, random, re, time, torch
from transformers import AutoTokenizer, AutoModelForCausalLM
from peft import LoraConfig, get_peft_model

MODEL = "Qwen/Qwen2.5-0.5B-Instruct"
EPOCHS = int(os.environ.get("EPOCHS", "1"))
MAX_EX = int(os.environ.get("MAX_EX", "6000"))
GRAD_ACC = 8
LR = 2e-4
OUT = "out-qwen/merged"
SYSTEM = "Você é o CLAUDIO, uma IA em português. Responda de forma curta, correta e educada."
random.seed(7)
torch.set_num_threads(os.cpu_count() or 4)

tok = AutoTokenizer.from_pretrained(MODEL)
model = AutoModelForCausalLM.from_pretrained(MODEL, torch_dtype=torch.float32)

pairs = []
for path in sorted(glob.glob("data/*.txt")):
    for block in open(path, encoding="utf-8").read().split("\n\n"):
        u = re.search(r"Usuário:\s*(.+)", block)
        a = re.search(r"CLAUDIO:\s*(.+)", block)
        if u and a:
            pairs.append((u.group(1).strip(), a.group(1).strip()))
random.shuffle(pairs)
pairs = pairs[:MAX_EX]
print("exemplos usados:", len(pairs), flush=True)
if not pairs:
    raise SystemExit("Nenhum exemplo em data/*.txt")

def encode(u, a):
    prompt = tok.apply_chat_template(
        [{"role": "system", "content": SYSTEM}, {"role": "user", "content": u}],
        tokenize=False, add_generation_prompt=True)
    full = prompt + a + "<|im_end|>\n"
    p_ids = tok(prompt, add_special_tokens=False)["input_ids"]
    f_ids = tok(full, add_special_tokens=False)["input_ids"]
    labels = [-100] * len(p_ids) + f_ids[len(p_ids):]
    return torch.tensor([f_ids]), torch.tensor([labels])

data = [encode(u, a) for u, a in pairs]

cfg = LoraConfig(r=16, lora_alpha=32, lora_dropout=0.05, task_type="CAUSAL_LM",
                 target_modules=["q_proj", "k_proj", "v_proj", "o_proj", "gate_proj", "up_proj", "down_proj"])
model = get_peft_model(model, cfg)
opt = torch.optim.AdamW([p for p in model.parameters() if p.requires_grad], lr=LR)
total = max(1, EPOCHS * len(data) // GRAD_ACC)
sched = torch.optim.lr_scheduler.LinearLR(opt, 1.0, 0.1, total_iters=total)

model.train()
step, t0 = 0, time.time()
for ep in range(EPOCHS):
    random.shuffle(data)
    run, n = 0.0, 0
    for i, (ids, lab) in enumerate(data):
        out = model(input_ids=ids, labels=lab)
        (out.loss / GRAD_ACC).backward()
        run += out.loss.item(); n += 1
        if (i + 1) % GRAD_ACC == 0:
            torch.nn.utils.clip_grad_norm_(model.parameters(), 1.0)
            opt.step(); sched.step(); opt.zero_grad(); step += 1
            if step % 100 == 0:
                print(f"epoca {ep} passo {step}/{total} perda {run / n:.3f} tempo {time.time() - t0:.0f}s", flush=True)
                run, n = 0.0, 0
    print("fim da época", ep + 1, flush=True)

model = model.merge_and_unload()
os.makedirs(OUT, exist_ok=True)
model.save_pretrained(OUT, safe_serialization=True)
tok.save_pretrained(OUT)
print("modelo salvo em", OUT, flush=True)
