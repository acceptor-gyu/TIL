학습이 되지 않은 모델은 당장 실행하면 거의 랜덤의 값을 출력할 것이다.
문제를 풀고 정답과 비교하고 얼마나 틀렸는지 확인하고 틀린 방향을 잡아가며 수정하는 과정을 반복하며 학습한다.
즉, 순전파 Forward가 동작하고, 손실에 대해서 계산하고, 역전파 Backward가 동작하고 파라미터를 업데이트한다.
이 과정을 담는다.

> 즉, 미니 모델이 실제로 데이터를 보고 학습하도록 만드는 학습 루프를 작성한다.

## 전체 흐름
데이터 준비 -> 하이퍼파라미터 설정 -> 모델/옵티마이저 생성 -> 학습 루프(N번 반복) -> 체크포인트 저장

학습 스텝 한 번에서 일어나는 일
> 배치 뽑기 -> 모델 예측(순전파) -> 손실 계산 -> 역전파 -> 파라미터 업데이트

이 한 스텝을 3,000번 반복하는 것이 학습이다.


## 데이터 준비
```python
VOCAB_TEXT = load_text()
chars, stoi, itos = build_vocab(VOCAB_TEXT)
data = encode(VOCAB_TEXT, stoi)       # 텍스트 -> 정수 인덱스 시퀀스  ex) [1, 2, 5, 8, ...]
n = int(0.9 * len(data))
train_data, val_data = data[:n], data[n:]
```
- 앞 90%는 학습용(train), 뒤 10%는 검증용(val)
- 근거: 모델이 한 번도 학습하지 않은 데이터(val)로 손실을 재야 패턴을 배운 건지 데이터를 외운 건지(과적합) 구분할 수 있다.


## 파라미터 vs 하이퍼파라미터
| | 파라미터 | 하이퍼파라미터 |
|---|---|---|
| 누가 정하나 | 모델이 학습하면서 스스로 바꾼다 | 사람이 학습 전에 미리 정한다 |
| 예시 | Linear 레이어의 weight, 임베딩 테이블, Q·K·V 가중치 | 학습 횟수, 배치 크기, 학습률, 레이어 수 |
| 개수 | 824,320개 | 몇 개의 설정값 |

```python
VOCAB = len(chars)  # 65 - 어휘 전체 크기
N_EMBD = 128        # 각 토큰을 몇 차원 벡터로 표현할지
N_HEAD = 4          # 어텐션 헤드 수 (128차원을 4개 헤드가 32차원씩 나눠서 본다)
N_LAYER = 4         # TransformerBlock 층 수 - 쌓을수록 문맥을 반영한 표현으로 바뀐다
BLOCK_SIZE = 128    # 모델이 한 번에 볼 수 있는 최대 토큰 길이
BATCH_SIZE = 32     # 한 스텝에서 동시에 학습할 시퀀스 개수
ITERS = 3000        # 전체 학습 스텝 수
EVAL_INTERVAL = 300 # 몇 스텝마다 손실을 측정/출력할지
EVAL_BATCHES = 20   # 손실 측정 시 몇 개 배치를 뽑아 평균낼지
LR = 3e-4           # 학습률
```
- `EVAL_INTERVAL` 근거: 중간중간 모델이 잘 학습되고 있는지 확인하기 위함. 매 스텝 측정하면 측정 비용이 학습보다 커진다.
- `EVAL_BATCHES` 근거: 배치는 무작위로 뽑히기 때문에 배치 하나만 보고 판단하면 편차가 크다. 20개를 평균내서 안정적인 값을 본다.
- `LR = 3e-4` 근거: 학습률은 파라미터를 한 번에 얼마나 크게 움직일지 정하는 값이다. 너무 크면 손실이 튀며 발산하고, 너무 작으면 학습이 느리다. 3e-4는 Adam 계열 옵티마이저에서 널리 쓰이는 무난한 시작값이다.


## 재현성 - 시드 고정
```python
torch.manual_seed(1337)
```
- 난수 시드를 고정한다.
- 근거: 파라미터 초기값, 배치 시작 위치(`torch.randint`), 생성 시 샘플링 모두 난수를 쓴다. 시드를 고정하면 몇 번을 실행해도 같은 결과가 나와 실험을 비교·재현할 수 있다.


## 모델과 옵티마이저
```python
model = MiniGPT(VOCAB, N_EMBD, N_HEAD, N_LAYER, BLOCK_SIZE)
opt = torch.optim.AdamW(model.parameters(), lr=LR)
```
- `model.parameters()` → 모델 안의 학습 가능한 모든 파라미터 (토큰 임베딩, 위치 임베딩, 어텐션의 QKV, FFN 가중치 등)
- 모델은 손실을 `계산`할 수 있을 뿐이다. 손실을 계산하는 것만으로는 파라미터가 바뀌지 않는다.
- 손실을 줄이려면 파라미터를 실제로 업데이트해야 하고, 이 역할을 `옵티마이저`가 한다.

### AdamW
- 각 파라미터의 기울기(gradient)를 보고 "어느 방향으로, 얼마나 움직일지"를 결정한다.
- 근거
  - 기본 경사하강법(SGD)은 모든 파라미터에 같은 학습률을 적용한다.
  - Adam은 파라미터마다 과거 기울기의 평균(관성)과 크기를 기억해 `파라미터별로 보폭을 자동 조절`한다. → 학습률 튜닝에 덜 민감하고 빠르게 수렴
  - W(Weight decay)는 가중치가 너무 커지지 않도록 조금씩 줄여주는 규제를 Adam과 분리해서 올바르게 적용한 버전. 트랜스포머 학습의 사실상 표준이다.


## 손실 측정 - estimate_loss
학습 중에 손실이 얼마나 잘 줄어드는지 주기적으로 확인해야 한다.  
이 때, 훈련 데이터의 손실만 보는 것은 부족하다. 모델이 훈련 데이터를 `외워서` 손실을 낮출 수 있기 때문이다.  
그래서 훈련 손실과 검증 손실을 따로 본다.

```python
@torch.no_grad()
def estimate_loss():
    model.eval()
    out = {}
    for split, d in [("train", train_data), ("val", val_data)]:
        losses = []
        for _ in range(EVAL_BATCHES):
            x, y = get_batch(d, BLOCK_SIZE, BATCH_SIZE)
            _, loss = model(x, y)
            losses.append(loss.item())
        out[split] = sum(losses) / len(losses)
    model.train()
    return out   # {"train": train_loss, "val": val_loss}
```
- `@torch.no_grad()` → 측정은 학습이 아니므로 기울기를 계산하지 않는다. 메모리와 시간을 아낀다.
- `model.eval()` / `model.train()` → 모드 전환
  - 근거: dropout은 학습 중 일부 값을 랜덤하게 꺼서 특정 값에 의존하지 않게 하는 장치다. 평가할 때 랜덤하게 꺼버리면 측정값이 매번 흔들린다. 현재 모델의 실제 성능을 안정적으로 재기 위해 평가 모드로 바꾸고, 측정이 끝나면 다시 학습 모드로 돌려놓는다.
- `loss.item()` → 텐서 형태의 손실 값을 일반 파이썬 숫자로 꺼낸다.
- split별로 배치 20개의 손실을 평균내서 `out["train"]`, `out["val"]`에 저장

### 손실 곡선 읽는 법
| train loss | val loss | 해석 |
|---|---|---|
| ↓ | ↓ | 이상적인 학습. 일반화된 패턴을 배우는 중 |
| ↓ | ↑ 또는 정체 | `과적합` 의심. 모델이 훈련 데이터에 의존(암기)하기 시작 |
| 정체 | 정체 | 학습이 멈춤. 학습률, 모델 크기 등을 점검 |


## 학습 루프 - 실제로 파라미터가 업데이트되는 곳
```python
t0 = time.time()
for step in range(1, ITERS + 1):
    # 1. 가끔 손실 측정 및 출력
    if step == 1 or step % EVAL_INTERVAL == 0 or step == ITERS:
        losses = estimate_loss()
        elapsed = time.time() - t0
        print(f"step {step:5d}  train {losses['train']:.4f}  val {losses['val']:.4f}  ({elapsed:.0f}s)", flush=True)

    x, y = get_batch(train_data, BLOCK_SIZE, BATCH_SIZE)  # 2. 훈련 배치를 하나 뽑는다 (문제와 정답)
    _, loss = model(x, y)                                 # 3. 순전파 + 손실 계산 (문제를 풀어보고 채점)
    opt.zero_grad(set_to_none=True)                       # 4. 이전 gradient 삭제
    loss.backward()                                       # 5. 역전파 (무엇을 얼마나 고칠지 계산)
    opt.step()                                            # 6. 파라미터 업데이트 (실제로 고친다)
```

### 1. 배치 뽑기 - 문제와 정답
```
데이터 일부: [11, 25, 37, 42, 9],  block_size = 4
x: [11, 25, 37, 42]   <- 문제
y: [25, 37, 42, 9]    <- 정답 (x를 한 칸 민 것)
```
- x, y의 형태: (BATCH_SIZE, BLOCK_SIZE) = (32, 128)
- 검증 데이터가 아닌 `train_data`에서만 뽑는다.

### 2. 순전파와 손실 계산
- `model(x, y)` → 입력과 정답을 함께 넣으면 logits와 함께 크로스 엔트로피 손실을 돌려준다.
- 손실 = 32 x 128 = 4,096개 위치의 "다음 토큰 예측"을 채점한 평균

### 3. zero_grad - 이전 gradient 지우기
- 근거: PyTorch는 `backward()`를 호출할 때마다 기울기를 기존 값에 `누적(더하기)`한다. 지우지 않으면 이전 스텝의 기울기가 섞여 엉뚱한 방향으로 업데이트된다.
- `set_to_none=True` → 0으로 채우는 대신 아예 None으로 만들어 메모리 쓰기를 줄인다.

### 4. backward - 역전파
- 손실에서 출발해 연산을 거꾸로 따라가며 `모든 파라미터의 기울기`(손실을 줄이려면 이 값을 어느 방향으로 얼마나 바꿔야 하는지)를 계산한다.
- PyTorch의 `자동 미분`이 담당. 모델 코드에는 미분 식을 한 줄도 쓰지 않았다.

### 5. step - 파라미터 업데이트
- 옵티마이저가 계산된 기울기를 보고 파라미터를 실제로 조금 움직인다.
- 이 한 번의 움직임이 "확률 분포를 정답 쪽으로 당기는" 작업이다.

> 순서가 중요하다: zero_grad → backward → step  
> 기울기를 비우고, 새로 계산하고, 그 기울기로 업데이트한다.

### 출력 조건
- `step == 1` → 학습 전 출발점 확인
- `step % EVAL_INTERVAL == 0` → 300스텝마다
- `step == ITERS` → 마지막 결과
- `flush=True` → 출력을 버퍼에 쌓아두지 않고 즉시 터미널에 보여준다. 학습이 길어도 진행 상황을 실시간으로 볼 수 있다.


## 학습 결과
CPU에서 `python train.py`를 실행한 실제 출력 (약 4분 30초)
```
파라미터 수 824,320, 어휘 65, layer=4, head=4, n_embd=128, block=128
step     1  train 4.3934  val 4.3905  (2s)
step   300  train 2.4600  val 2.4655  (28s)
step   600  train 2.2877  val 2.2946  (54s)
step   900  train 2.1011  val 2.1442  (82s)
step  1200  train 1.9827  val 2.0479  (107s)
step  1500  train 1.8691  val 1.9768  (132s)
step  1800  train 1.7864  val 1.9196  (157s)
step  2100  train 1.7276  val 1.8670  (182s)
step  2400  train 1.6658  val 1.8380  (210s)
step  2700  train 1.6214  val 1.7818  (243s)
step  3000  train 1.5757  val 1.7487  (273s)
checkpoint.pt 저장 완료
```

크로스 엔트로피 손실값

- 출발점 4.39
  - 65개 문자 중 무작위로 고르는 수준의 손실은 -ln(1/65) ≈ 4.17이다.
  - 초기 파라미터가 완전히 균등한 분포를 내놓지 않아 그보다 약간 높다. → 학습 전 모델은 사실상 랜덤
- 처음 300스텝에서 손실이 가장 크게 떨어진다. (4.39 → 2.46)
  - 어떤 문자가 자주 나오는지, 공백과 줄바꿈 위치 같은 쉬운 패턴부터 배운다.
  - 이후에는 단어와 문맥 같은 어려운 패턴이라 감소 폭이 점점 줄어든다.
- 최종 val 1.75
  - e^1.75 ≈ 5.8 → 다음 문자를 65개가 아니라 약 6개 후보 중에서 고르는 정도로 불확실성이 줄었다는 뜻
- train과 val의 차이 (0.005 → 0.17)
  - 둘 다 계속 내려가고 있으므로 아직 과적합은 아니다.
  - 하지만 간격이 점점 벌어지고 있어, 더 오래 학습하면 val이 정체되는 지점이 올 수 있다. 이때 dropout을 켜는 것을 고려한다.


## 체크포인트 저장
학습이 끝나면 모델의 상태를 파일로 저장한다. 이 파일을 `체크포인트`라고 부른다.  
학습된 모델을 나중에 다시 불러와 (다시 학습하지 않고) 바로 생성에 쓰기 위한 파일이다.

```python
torch.save(
    {
        "state_dict": model.state_dict(),
        "chars": chars,
        "config": {"n_embd": N_EMBD, "n_head": N_HEAD, "n_layer": N_LAYER, "block_size": BLOCK_SIZE},
    },
    "checkpoint.pt",
)
```
| 키 | 내용 | 저장하는 이유 |
|---|---|---|
| state_dict | 모델의 모든 학습된 파라미터 | 학습 결과 그 자체 |
| chars | 어휘 목록 | 같은 stoi/itos를 복원해야 토큰 ID ↔ 문자가 학습 때와 똑같이 대응된다 |
| config | 모델 구조 설정값 | state_dict는 숫자만 담고 있어서, 같은 모양의 모델을 먼저 만들어야 값을 끼워 넣을 수 있다 |

> 불러올 때는 config로 MiniGPT를 같은 구조로 만들고 → `load_state_dict(state_dict)`로 파라미터를 채우고 → chars로 어휘를 복원한다.


## 학습 루프 관찰, 그리고 생성과 샘플링까지

### train.py 결과에 따른 분석
위 `학습 결과`의 로그를 생성 품질과 연결해서 보면 다음과 같다.

| 구간 | 손실 | 모델이 배운 것 (추정) |
|---|---|---|
| step 1 | 4.39 | 아무것도 없음. 65개 문자를 거의 균등하게 찍는다 |
| ~ step 300 | 2.46 | 문자 빈도. 공백, 소문자 모음, 줄바꿈이 자주 나온다는 것 |
| ~ step 1500 | 1.97 | 짧은 단어와 철자 패턴 (the, and, thou), 대사 형식 |
| ~ step 3000 | 1.75 | 대본 형식(`이름:` + 줄바꿈), 줄 길이, 구두점. 의미는 아직 없음 |

- 손실은 "다음 문자를 얼마나 확신하는가"를 나타낼 뿐, 문장이 말이 되는지를 직접 재지는 않는다.
- 그래서 손실 수치만으로 판단하지 않고, 실제로 텍스트를 생성해서 눈으로 확인하는 단계가 필요하다. → generate.py

### generate.py - 체크포인트를 불러와 생성하기
```python
ckpt = torch.load("checkpoint.pt", weights_only=False)
chars = ckpt["chars"]
cfg = ckpt["config"]
stoi = {c: i for i, c in enumerate(chars)}     # 저장된 chars로 학습 때와 같은 어휘 사전 복원
itos = {i: c for c, i in stoi.items()}

model = MiniGPT(len(chars), cfg["n_embd"], cfg["n_head"], cfg["n_layer"], cfg["block_size"])  # 같은 구조로 재현
model.load_state_dict(ckpt["state_dict"])       # 학습된 가중치 채우기
model.eval()                                    # 추론 모드 (dropout off)

prompt = "ROMEO:"
context = torch.tensor([[stoi[c] for c in prompt]], dtype=torch.long)   # (1, 6) 형상
out = model.generate(context, max_new_tokens=200, temperature=...)
```
- `weights_only=False` → 체크포인트에 텐서뿐 아니라 파이썬 객체(chars 리스트, config 딕셔너리)가 들어 있어서 그대로 불러온다.
  - 주의: 이 옵션은 파일 안의 파이썬 객체를 실행할 수 있으므로 직접 만든(신뢰할 수 있는) 파일에만 사용한다.
- 프롬프트 `"ROMEO:"`를 인덱스로 바꿔 배치 차원을 붙인 (1, 6) 텐서로 만든다.
- 같은 모델로 세 가지 샘플링 방식을 비교한다. 비교를 공정하게 하려고 샘플링 전에 `torch.manual_seed(42)`로 시드를 맞춘다.

### generate.py 결과에 따른 분석
```text
=== greedy (temperature 1e-9) ===
ROMEO:
The shall the shall the see the seed the soul the stand
To man the sone the see the with the soul to thee
The shall and the say the say the says and the say
That the say the shall be the say the says

=== temperature 1.0 ===
ROMEO:
O, look and to you morrect sun.

SICINIUS:
A faul your are cedre mage aqure?

QUEEN ELIZABEgRETHBARD:
For their
cervied fameldement, hing that not, a more harged not
Whencen if to but thy care as, bu

=== top-k 10, temperature 1.0 ===
ROMEO:
O, to so mady, in thought: since on a tongue for
Wore take her said on, the craid
to all fland her,
To thou, and are whend mine o'er hinder fleed
By the fand for inded, was it hear,--
It mine you, bu
```

| 방식 | 동작 | 결과 | 원인 |
|---|---|---|---|
| greedy (temperature 1e-9) | 매번 확률이 가장 높은 문자만 고른다 | "the shall the say..." 같은 반복 루프 | temperature가 0에 가까우면 분포가 사실상 argmax가 된다. 가장 흔한 패턴(the, sh-, s-)으로 계속 빨려 들어가고 빠져나올 무작위성이 없다 |
| temperature 1.0 | 학습된 분포 그대로 샘플링 | 다양하지만 `ELIZABEgRETHBARD`, `aqure` 같은 깨진 철자 | 확률이 낮은 꼬리 쪽 문자도 가끔 뽑힌다. 한 번 이상한 문자가 뽑히면 그 뒤 문맥 전체가 흔들린다 |
| top-k 10, temperature 1.0 | 상위 10개 후보 안에서만 샘플링 | 반복도 적고 철자도 비교적 안정적 | 말이 안 되는 저확률 꼬리를 잘라내면서도 무작위성은 유지 |

- 같은 모델(같은 가중치)인데도 `샘플링 방식만으로` 출력 품질이 크게 달라진다.
- 세 방식 모두에서 모델이 확실히 배운 것
  - 대본 형식: `이름:` → 줄바꿈 → 대사, 등장인물 이름은 대문자 (`SICINIUS:`)
  - 셰익스피어풍 단어: thou, thee, thy, o'er, mine
  - 줄 길이, 쉼표·마침표·`--` 같은 구두점 사용
- 아직 못 배운 것
  - 의미와 문법. `mady`, `fland`, `whend`처럼 그럴듯하지만 없는 단어
  - 문자 단위 모델 + 3,000스텝 + 82만 파라미터의 한계. 문자 하나하나를 맞춰야 단어가 완성되기 때문에 철자에 많은 용량을 쓴다.

## 그냥 Ollama를 쓰면 되는 거 아닌가? 무엇이 다른걸까?

```shell
1. ollama 설치하기
brew install ollama 

2. ollama 서버 실행
ollama serve

3. ollama를 사용하여 모델 다운로드 하기
ollama pull "모델 이름"
# ex : ollama pull llama3.2

4. ollama가 현재 다운로드 받은 로컬 모델 리스트
ollama list

```
미니 GPT의 규모
- 학습 데이터: 간단한 1MB 텍스트 파일
- 파라미터 수: 0.8M (약 80만 개)
- 학습 시간: CPU 기준 약 10분

반면, llama3.2는 수십억 개의 파라미터를 가진 모델이다. 다른 옵션들도 비교할 수 없을 만큼 차이가 난다.

하지만, 근본적으로 동일하다. 토큰 임베딩, 위치 임베딩, 트랜스포머 블록, 어텐션, FFN, 레이어 정규화, 다음 토큰 예측 헤드 등

> 같은 원리가 규모에 따라서 얼마나 다른 결과를 만들어 내는지 체감하는 것이 목표이다.

### 미니 GPT와 llama3.2 비교
```text
python compare.py
=== 내 미니 GPT (셰익스피어 학습) ===
ROMEO:
O, to so mady, in thought: since on a tongue for
Wore take her said on, the craid
to all fland her,
To thou, and are whend mine o'er hinder fleed
By the fand for inded, was it hear,--
It mine you, bu

=== Ollama llama3.2 ===
"O, fairest Juliet, thou dost entwine my heart
In tender threads of love, a sweet despair.
Thy lips, they whisper secrets, and my soul
Doth beat with fervent passion, beyond all care.
In thine eyes, I see a love most true,
And with thy touch, my heart is forever new."
```
이 차이를 만들어내는 것은 파라미터 수, 학습 데이터의 양/다양성, 학습에 투입된 시간과 자원이다. 이를 스케일링이라고 부른다.

### 미니 GPT 코드 중간 정리
> data.py
>> 텍스트 다운로드, 고유 문자를 추리고 정수 인덱스로 바꾸는 tokenizer  
>> 긴 텍스트 시퀀스에서 랜덤하게 조각을 잘라 배치로 묶는 로직 추가  
>> 모델이 한 번에 한 배치씩 소화할 수 있도록 데이터 공급
> 
> model.py (핵심)
>> self-attention을 단순한 형태로 구현  
>> 인과 마스킹(causal masking)을 추가해서 미래 토큰을 참조하지 못하도록 함  
>> 어텐션을 여러 헤드로 병렬 실행하는 다중 헤드 어텐션  
>> 피드 포워드 층, 잔차 연결, 레이어 정규화를 쌓아가면서 트랜스포머 블록 생성  
>> 학습된 확률 분포에서 토큰을 하나씩 뽑아내는 메서드
> 
> train.py
>> 실제 학습을 동작시키는 파일
>> 배치를 꺼내고, 손실을 계산하고, 역전파를 돌리고, 파라미터를 갱신하는 루프  
>> 학습 중간 중간에 일정 스텝마다 `train loss`와 `val loss`를 출력하면서 학습이 올바르게 진행 중인지 확인  
>> 학습이 완료되면 `checkpoint.pt`에 파라미터 저장
> 
> generate.py
>> checkpoint.pt를 불러와서 텍스트를 실제로 생성  
>> 1. 다음 토큰 확률 분포에서 가장 높은 값만 고르는 그리디(greedy) 방식  
>> 2. temperature로 확률 분포를 조절하는 방식
>> 3. 상위 K개 후보만 남기고 그 안에서 샘플링하는 Top-K 방식
>> 위 세 가지 방식으로 비교 -> 같은 모델이라도 샘플링 방식에 따라서 출력이 달라진다.
>
> compare.py
>> 만든 미니 GPT 모델과 llama3.2 모델을 비교  
>> 근본적인 원리는 동일하며 결과가 다른 것은 데이터셋과 학습 시간이 부족한 차이다.  
>> 미니 GPT는 코어를 학습하기 위해 만든 것이다.

토큰화 방식에도 차이가 있다. 미니 GPT에서는 문자 단위 토큰화를 구성했는데 실전에서는 BPE(Byte Pair Encoding)나 서브워드 단위 토큰화를 사용한다.

자주 등장하는 단어 조각을 하나의 토큰으로 묶어서 같은 시퀀스 길이 안에 더 많은 의미를 담아내는 패턴
> 서브워드 단위 토큰화
>> 문자와 단어 사이 크기의 `단어 조각(subword)`을 토큰으로 쓰는 방식  
>> 자주 나오는 단어는 통째로 토큰 하나, 드문 단어는 아는 조각 여러 개로 쪼갠다.  
>> ex) "playing" → `play` + `ing`, "unhappiness" → `un` + `happi` + `ness` (예시이며 실제 분할은 학습된 어휘에 따라 다르다)  
>> 조각을 만드는 알고리즘으로 BPE(GPT, llama), WordPiece(BERT), Unigram(SentencePiece) 등이 있다.
> 
> BPE (Byte Pair Encoding)
>> 서브워드 어휘를 만드는 대표적인 알고리즘  
>> 1. 모든 텍스트를 문자(또는 바이트) 단위로 쪼갠 상태에서 시작  
>> 2. 가장 자주 붙어서 나오는 인접한 쌍을 찾아 하나의 새 토큰으로 합친다. (ex: `l` + `o` → `lo`, `lo` + `w` → `low`)  
>> 3. 원하는 어휘 크기가 될 때까지 2번을 반복  
>> 바이트 단위로 시작하면(byte-level BPE) 어떤 문자든 최악의 경우 바이트로 표현할 수 있어 모르는 문자(OOV)가 생기지 않는다.  
>> 어휘 크기: GPT-2 약 5만 개, llama3 계열 약 12.8만 개 (미니 GPT는 65개)

| | 문자 단위 (미니 GPT) | 단어 단위 | 서브워드 (BPE 등) |
|---|---|---|---|
| 어휘 크기 | 매우 작음 (65) | 매우 큼 (수십만 이상) | 적당함 (수만 ~ 십수만) |
| 시퀀스 길이 | 매우 김 | 짧음 | 중간 |
| 처음 보는 단어 | 문제없음 | 처리 불가 (OOV) | 조각으로 쪼개 처리 |
| 토큰 하나의 의미 | 거의 없음 | 큼 | 적당함 |

> 같은 block_size(128 토큰)라도 문자 단위는 128글자, 서브워드는 대략 수십 단어를 본다.  
> 미니 GPT가 철자를 틀리는 문제(`mady`, `fland`)도 서브워드 토큰화에서는 단어 조각 자체가 하나의 토큰이라 크게 줄어든다.
