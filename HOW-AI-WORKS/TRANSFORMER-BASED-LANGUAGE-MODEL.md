트랜스포머를 밑바닥부터 짜고, 직접 학습시켜 본다.

> 만드는 모델과 실제 학습을 끝낸 LLM이 내놓은 출력을 비교하며, 원리는 같지만 규모는 다르다는 것을 확인한다.

## 전체 흐름
Tiny Shakespeare -> 문자 토크나이저 -> 트랜스포머 디코더 -> 다음 토큰 예측 -> 셰익스피어풍 생성 -> llama3.2 비교

## PyTorch의 역할
PyTorch는 `텐서 연산`과 `자동 미분`만 담당.  
모델 구조는 처음부터 한 줄씩 작성한다.
> 이 접근 방식으로 "이 코드가 왜 이렇게 생겼는지" 설명할 수 있다.

- 텐서(tensor) -> 행렬 곱, 전치, 슬라이싱
- 자동 미분 -> 역전파에 필요한 기울기 계산 지원

## 사용하는 도구
- 언어: Python 3.0+
- 프레임워크: PyTorch (torch>=2.2)
- 데이터: Tiny Shakespeare(약 1MB, 1,115,394 문자)
- CPU
  - 근거: 파라미터가 약 82만 개뿐인 작은 모델이라 GPU 없이도 학습할 수 있다.
- 토큰화: 문자 단위
  - 근거: 별도의 토크나이저 학습 없이 `sorted(set(text))` 한 줄로 어휘를 만들 수 있고, 어휘가 작아 임베딩과 출력 헤드도 작아진다.
- 어휘 크기: 65개

## 완성한 후 얻을 것
- 트랜스포머 디코더 구조를 `코드 수준`에서 이해
- 다음 토큰 예측 학습 흐름 파악
- 직접 학습시킨 모델과 실제 LLM 비교
- "원리는 같고 규모가 다르다"를 실감

## 미니 GPT의 큰 그림
입력부터 토큰 생성까지, 전체 흐름을 먼저 본다.  

### 하는 일 한 가지
지금까지 본 토큰 시퀀스를 받아, 다음에 올 토큰의 `확률 분포`를 출력한다.  
> "To be or not to"  -->  다음 토큰은?  -->  어휘 65개 각각의 확률

"be"가 확률이 높다면 "To be or not to be"를 얻는다. 이 새 시퀀스를 다시 입력으로 받아서 다음 토큰을 뽑는다.  
=> 앞서 생성한 출력을 다음 입력으로 되먹이는 `자기회귀(autoregressive) 방식`

## 전체 파이프라인
Text -> 토큰화 -> 임베딩(토큰 + 위치) -> 트랜스포머 블록 x N -> LayerNorm -> 출력 헤드 -> 샘플링

- 임베딩
  - 정수 인덱스로 표현된 각 토큰은 고정 크기의 실수 벡터로 변환
- 트랜스포머
  - 블록이 쌓임으로써 각 블록을 거칠수록 입력 시퀀스에 담긴 맥락이 풍부하게 표현됨
  - 블록 하나가 시퀀스를 받아서 같은 크기의 시퀀스를 내보내는 구조이기 때문에 블록을 많이 쌓아도 다음으로 넘길 때는 형태가 달라지지 않는다.
- LayerNorm(레이어 정규화)
  - 이 과정을 거치며 스케일이 안정화 됨
- 출력 헤드
  - 각 위치에서 어휘 전체에 대한 점수를 계산함
  - 어휘 크기만큼의 숫자 배열이 나오면 이것을 확률 분포로 바꾸고 토큰 하나를 뽑으면 한 단계의 파이프라인이 끝난다.

모델은 한 번에 한 토큰만 뽑는다.

### 단계별 텐서 형상
| 단계 | 형상 |
|---|---|
| 입력 토큰 ID | (B, T) |
| 토큰 임베딩 + 위치 임베딩 | (B, T, n_embd) |
| 트랜스포머 블록 x 4 | (B, T, n_embd) |
| 최종 LayerNorm (ln_f) | (B, T, n_embd) |
| 출력 헤드 → logits | (B, T, vocab_size) |

> B: 배치 크기(32) / T: 시퀀스 길이(최대 block_size = 128) / n_embd: 임베딩 차원(128) / vocab_size: 65

## 트랜스포머 블록 x N
블록 하나가 입력과 같은 형상을 내보낸다. 여러 번 쌓아도 형상이 유지된다. 블록을 거칠수록 문맥이 풍부해진다.

> 입력 (B, T, n_embd) -> 블록 통과 -> (B, T, n_embd)

### 자기 어텐션이 핵심인 이유
트랜스포머의 핵심 가치는 자기 어텐션이다.  
시퀀스 안의 모든 위치를 동시에 바라보면서, 다음 토큰 예측에 어느 위치를 `얼마나 참고할 지`를 학습한다.

장거리 의존 관계 포착
- RNN처럼 토큰을 하나씩 순서대로 전달하면, 멀리 떨어진 토큰의 정보는 여러 단계를 거치며 희미해진다.
- 어텐션은 모든 위치 쌍의 관련도를 `한 번의 행렬 곱`으로 직접 계산한다.
- 그래서 128칸 떨어진 토큰이라도 바로 옆 토큰과 똑같이 한 단계 만에 참고할 수 있다.
- 모든 위치를 병렬로 계산하기 때문에 학습 속도도 빠르다.

## 다음 토큰 예측 (본질)
모델은 지금까지의 토큰 시퀀스를 보고, 어휘 65개 각각에 대해 "다음에 올 확률"을 출력한다.

학습
- 정답 토큰의 확률이 높아지도록 파라미터를 조금씩 조정하는 것, 이것을 수백만 번 반복한다
- 즉, 확률 분포를 정답쪽으로 당기는 작업

## 임베딩 - 토큰을 벡터로
어휘 크기 행, 임베딩 차원 열의 표에서 토큰 번호로 해당 행을 꺼낸다. 이 표 자체가 학습된다.

> 인덱스 5 -> 128차원 벡터. 비슷한 역할의 토큰이 학습 후 비슷한 방향의 벡터를 갖는다.

## 어텐션의 직관
각 위치가 시퀀스 안의 다른 위치들과 얼마나 관련 있는지를 가중치로 계산하고, 그 가중치에 따라 다른 위치의 정보를 끌어올린다.

> "not"을 볼 때 앞쪽 "be"와 "or"를 얼마나 참고할지 - 모델이 스스로 학습된다.

## 위 세 개념이 맞물리는 흐름
토큰 시퀀스 -> 임베딩 - 각 토큰이 벡터로 -> 어텐션 - 위치 간 정보 교환 -> 다음 토큰 예측 - 어휘 크기 확률 분포

## 환경 세팅
```shell

mkdir mini-gpt && cd mini-gpt   # 작업할 디렉토리 생성  
python3 -m venv .venv   # .venv라는 독립된 가상 환경 생성  
source .venv/bin/activate   # 가상 환경 활성화

# 가상 환경을 활성화시킨 상태에서 설치하는 패키지는 모두 이 프로젝트 안에서만 기록된다.
# 프로젝트별 의존성을 분리할 수 있다.

vi requirements.txt -> torch>=2.2 작성  
pip install --upgrade pip  
pip install -r requirements.txt
```

설치 확인
```python
import torch
print("torch", torch.__version__, "cpu mode" if not torch.cuda.is_available() else "cuda available")
# torch 2.x cpu mode
```


## 문자 토크나이저
> 토큰화(tokenization) - 텍스트를 모델이 입력으로 받을 수 있는 숫자 단위로 분해하는 과정  
> 모델은 문자 그 자체를 다룰 수 없다. 각 단위에 대응하는 정수 인덱스를 받아서 처리한다.

```python
def build_vocab(text: str):
    chars = sorted(set(text))                   # set으로 중복 제거, sorted로 정렬
    stoi = {c: i for i, c in enumerate(chars)}  # 문자 -> 정수 인덱스
    itos = {i: c for c, i in stoi.items()}      # 정수 인덱스 -> 문자
    return chars, stoi, itos

def encode(text: str, stoi: dict) -> torch.Tensor:
    return torch.tensor([stoi[c] for c in text], dtype=torch.long)

def decode(ids, itos: dict) -> str:
    return "".join(itos[int(i)] for i in ids)
```

- `sorted`로 순서를 고정해야 실행할 때마다 어휘 사전이 달라지지 않는다.
- `encode`가 `long` 타입 정수 텐서를 반환하는 이유 → 인덱스 값을 임베딩 테이블의 `행 번호`로 바로 넘겨야 하기 때문
- 인코딩 → 디코딩 결과가 원문과 같은지 확인한다. (라운드 트립 검증)

```
First Citizen:
Before we proce
[18, 47, 56, 57, 58, 1, 15, 47, 58, 47, 64, 43, 52, 10, 0, 14, 43, 44, 53, 56, 43, 1, 61, 43, 1, 54, 56, 53, 41, 43]
First Citizen:
Before we proce
```
> 0은 줄바꿈(`\n`), 1은 공백. 정렬된 순서라 특수문자 → 대문자 → 소문자 순으로 번호가 매겨진다.

전체 데이터는 앞 90%를 학습용(train), 뒤 10%를 검증용(val)으로 나눈다.
> 근거: 학습에 쓰지 않은 텍스트에서 손실을 재야 모델이 패턴을 배운 건지, 학습 데이터를 외운 건지(과적합) 구분할 수 있다.  
> 무작위로 섞지 않고 앞뒤로 자르는 이유는 block_size만큼 잘라낸 조각이 train과 val에 겹쳐 들어가는 것을 막기 위해서다.


## 배치와 시퀀스 패턴, 토큰/위치 임베딩

> 모델은 텍스트를 어떤 단위로 볼까 
>> 모델에게 직접적으로 큰 토큰 시퀀스를 한 번에 보낼 수 없다.   
>> 메모리도 부족하고, 모델이 어디부터 어디까지 의미있는 문맥인지 구분하기 어렵기 때문이다.

-> 텍스트에서 고정 길이의 짧은 조각을 잘라서 학습에 사용한다. 이를 `block_size`라고 부른다. (모델이 한 번에 볼 수 있는 컨텍스트 윈도우 크기)


### 토큰 예측에 대한 핵심 구조 - 입력 x와 정답 y
임의의 위치 i에서 입력 시퀀스 x를 자르고, 정답 시퀀스 y는 `한 칸 오른쪽으로 민 것`으로 만든다.

```
x = data[i     : i + block_size]
y = data[i + 1 : i + block_size + 1]
```

block_size = 4, "hello" -> x: "hell", y: "ello"

| 위치 | 입력까지 본 문맥 | 정답 |
|---|---|---|
| 0 | h | e |
| 1 | h, e | l |
| 2 | h, e, l | l |
| 3 | h, e, l, l | o |

> 시퀀스 하나에서 예측 문제가 block_size개 나온다.  
> 위치 t의 정답은 y[t]이고, 위치 t는 0 ~ t까지의 입력만 보고 예측한다. (뒤에 나오는 인과 마스킹이 이것을 보장)


### 배치
이를 구현하기 위해 배치로 묶어서 한 번에 처리한다.
시퀀스 하나씩 꺼내서 처리해도 되지만
1. 느리다.
2. 시퀀스 하나의 패턴에 과하게 반응해 모델의 안정성이 흔들릴 수 있다.

위 두 가지 이유로 여러 시퀀스를 묶어 한 번에 forward, backward를 돌린다. 이를 `배치`라고 부른다.  
각 배치하는 시퀀스는 데이터 텐서에서 서로 다른 임의의 시작 위치를 골라서 자른다.  
> 근거: 시작 위치가 고정되면 모델이 매번 같은 조각만 보게 된다. 임의로 고르면 스텝마다 텍스트 전체의 다양한 부분을 고르게 학습한다.

이 때, 한 번에 처리하는 시퀀스의 개수를 `배치 사이즈`라고 한다.

```python
def get_batch(data, block_size, batch_size):
    ix = torch.randint(0, len(data) - block_size - 1, (batch_size,))  # 임의의 시작 위치 batch_size개
    x = torch.stack([data[i : i + block_size] for i in ix])           # 1차원 텐서 여러 개를 쌓아 2차원으로
    y = torch.stack([data[i + 1 : i + block_size + 1] for i in ix])
    return x, y   # 둘 다 (batch_size, block_size)
```

```
x 형태: torch.Size([32, 128]), y 형태: torch.Size([32, 128])
x[0] 앞 10개: [21, 1, 46, 39, 60, 43, 1, 44, 56, 53]
y[0] 앞 10개: [1, 46, 39, 60, 43, 1, 44, 56, 53, 51]   # x를 한 칸 민 값
```


## 임베딩 두 가지
단순히 문자를 가리키는 숫자를 의미있는 숫자 벡터로 변환한다.
> 토큰 임베딩
>> 어휘 65개 X 128차원 (행: 어휘 크기, 열: 임베딩 차원)
>> 각 문자를 벡터로 (정수 인덱스를 벡터로 바꿔주는 학습 가능한 행렬)

> 위치 임베딩
>> 위치 0-127 X 128차원  
>> 순서 정보 추가
>> 토큰 임베딩만 있으면 "나는 너를 좋아해"와 "너를 나는 좋아해"를 구분할 수 없다. 어텐션 연산 자체는 순서를 모르기 때문이다.

> 둘이 더해서 트랜스포머 블록에 넘긴다.
>> 근거: 두 임베딩의 차원이 n_embd로 같아서 이어붙이지(concat) 않고 더하기만 해도 된다. 차원이 늘지 않으니 이후 모든 레이어의 크기가 그대로 유지된다.  
>> 위치 임베딩도 `nn.Embedding`으로 학습시키는 방식은 GPT-2와 같다. (원조 트랜스포머는 고정된 사인/코사인 함수를 사용)

```python
B, T = idx.shape                                     # (B, T)
pos = torch.arange(T, device=idx.device)             # [0, 1, ..., T-1]
x = self.tok_emb(idx) + self.pos_emb(pos)[None, :, :]
# tok_emb(idx): (B, T, n_embd)
# pos_emb(pos): (T, n_embd) -> [None]으로 (1, T, n_embd) -> 배치 차원으로 브로드캐스팅
```
- `device=idx.device` → 입력이 CPU에 있으면 CPU에, GPU에 있으면 GPU에 위치 텐서를 만든다.
- 위치 임베딩은 block_size까지만 정의되어 있으므로 T는 block_size를 넘으면 안 된다.


## self-attention(자기 어텐션)과 multi-head attention(다중 헤드 어텐션)
> `self-attention`은 사실상 Transformer 모델에서 가장 핵심적인 연산  
> 즉, 입력을 받아서 실제로 처리하는 모델의 역할

언어 모델의 목표 - 지금까지 나온 토큰을 보고 다음 토큰을 예측  
하지만, 앞에 나온 토큰들이 모두 중요한 의미를 담고 있지 않을 수 있다.  
어떤 위치의 토큰은 중요한 정보를 제공하지만, 어떤 위치는 전혀 관련이 없을 수 있다.  
이 때, 어떤 토큰이 중요하고 어떤 토큰을 얼마나 참고하는지 사용되는 개념이 `self-attention`이다.

시퀀스 안에 각 위치는 다른 모든 위치와 얼마나 관련이 되어 있는지를 나타내는 가중치를 계산한다.
그 가중치에 따라 다른 위치의 정보를 끌어와서 표현을 새롭게 갱신한다.  
이를 반복하면 처음에는 단순한 임베딩 벡터였던 값들이 점점 문맥을 담은 표현으로 변해간다.

Self-Attention 학습을 할 때는 `세 가지 입력 벡터(질의(Q, Query), 키(K, Key), 값(V, Value))`를 나눠줘야 한다.
이 세 가지는 모두 같은 입력 벡터에서 출발하지만, 별도의 학습 가능한 변환을 거쳐 만들어진다.

| | 의미 | 역할 |
|---|---|---|
| Q (Query) | "내가 지금 무엇을 찾고 있는가" | 다음 예측을 위해 필요한 정보의 종류 |
| K (Key) | "나는 어떤 종류의 정보를 가지고 있지?" | 각 위치의 토큰이 자신을 소개하는 라벨 |
| V (Value) | "이게 내 값이야" | 참조 대상이 되었을 때 실제로 건네주는 값 |

> 한 위치의 Q와 모든 위치의 K를 각각 내적해서 점수를 구한다. 점수가 높다 => Q와 K가 잘 맞는다.
>> "the cat sat"에서 "sat"의 Q는 "동사 앞에 어떤 주어가 왔지?"  
>> "the"의 K는 관사, "cat"의 K는 명사(주어) → "sat"의 Q와 "cat"의 K가 잘 맞아 점수가 높다.

Attention을 계산하려면 입력 X값에서 Q, K, V를 각각 뽑아줘야 한다.  
세 행렬을 따로 만들 수도 있고, 하나의 레이어로 세 벡터를 한 번에 뽑은 뒤 잘라내는 방식을 생각해 볼 수도 있다.

미니 GPT는 후자를 사용한다.
> 근거: 세 번의 행렬 곱을 한 번의 큰 행렬 곱으로 처리하므로 더 효율적이다. 가중치를 이어붙인 것과 같아서 따로 만든 경우와 표현력도 동일하다.
```python
self.qkv = nn.Linear(n_embd, 3 * n_embd, bias=False)  # C차원 -> 3C차원으로 한 번에
q, k, v = self.qkv(x).chunk(3, dim=-1)                 # 마지막 차원을 3등분 -> 각각 (B, T, C)
```

### 어텐션 점수
```python
att = (q @ k.transpose(-2, -1)) / (self.head_dim ** 0.5)
# [B, head, T, dim] @ [B, head, dim, T] ==> [B, head, T, T]
```
- `k.transpose(-2, -1)` → 마지막 두 축만 전치
- 결과 (T, T) 행렬의 (i, j) 칸 = "위치 i가 위치 j를 얼마나 참고할지"에 대한 점수

### 포화 현상
- 차원이 커질수록 내적 값의 크기도 커진다. (dim개 항을 더하므로 분산이 dim에 비례)
- 값이 매우 크거나 작아지면 softmax 출력이 극단적인 값(거의 1, 나머지 거의 0)에 쏠린다.
- 이 상태에서는 기울기가 0에 수렴해 학습이 거의 진행되지 않는다. 이것을 `포화 현상`이라고 한다.
- 그래서 `√head_dim`으로 나눠 점수의 스케일을 일정하게 맞춘다. → `Scaled` Dot-Product Attention

### 인과 마스크
위 점수를 그대로 쓰면 어떤 위치든 자신보다 `뒤에 오는 위치`의 정보까지 볼 수 있게 된다.  
언어 모델의 목표는 현재까지의 토큰을 보고 다음 토큰을 예측하는 것인데, 학습할 때 정답인 미래 토큰을 미리 참고하면 모델이 진짜 패턴을 배우지 못한다. (정답을 보고 푸는 시험)  
이를 방지하기 위해 `인과 마스킹(causal masking)`이 필요하다.

```python
mask = torch.tril(torch.ones(block_size, block_size)).view(1, 1, block_size, block_size)
self.register_buffer("mask", mask)
```
```
torch.ones          torch.tril (하삼각행렬)
1 1 1 1             1 0 0 0
1 1 1 1     ->      1 1 0 0
1 1 1 1             1 1 1 0
1 1 1 1             1 1 1 1
```
- 행 = 현재 위치, 열 = 참고할 위치. 0인 칸이 "미래"
- `.view(1, 1, ...)` → 배치, 헤드 차원으로 브로드캐스팅하기 위해 앞에 두 차원을 추가
- `register_buffer` → 학습되는 파라미터는 아니지만 모델과 함께 저장되고 같은 device로 이동하는 텐서

```python
att = att.masked_fill(self.mask[:, :, :T, :T] == 0, float("-inf"))
att = F.softmax(att, dim=-1)
```
- 미래 위치(0인 칸)를 `-inf`로 덮어쓴다.
- softmax에서 e^(-inf) = 0 이므로 해당 위치의 가중치는 정확히 0이 된다.
- softmax를 거치면 단순한 점수가 "각 토큰을 얼마나 참고할지"를 나타내는 가중치(합이 1)가 된다.

### 다중 헤드 어텐션 (multi-head)
어텐션 하나는 한 가지 관점의 관련도만 학습한다. 헤드를 여러 개 두면 "문법적 관계", "가까운 글자", "앞 단어" 등 서로 다른 관점을 병렬로 볼 수 있다.

```python
assert n_embd % n_head == 0          # 임베딩 차원이 헤드 수로 나누어 떨어져야 한다
self.head_dim = n_embd // n_head     # 128 // 4 = 32 -> 각 헤드는 32차원씩 담당

q = q.view(B, T, self.n_head, self.head_dim).transpose(1, 2)   # (B, T, C) -> (B, n_head, T, head_dim)
```
- C를 (n_head, head_dim)으로 쪼갠 뒤 transpose로 헤드 차원을 앞으로 가져온다.
- 이렇게 하면 헤드별 어텐션을 행렬 곱 한 번에 따로 계산할 수 있다.
- 파라미터 수는 늘지 않는다. 같은 128차원을 4조각으로 나눠 쓰는 것뿐이다.


## attention(self-attention, multi-head attention) 복습
> self-attention
>> 문장 안에 각 토큰이 다른 토큰들을 참고해서 자신을 표현하는 구조

`CausalSelfAttention.forward` 전체 흐름
```python
def forward(self, x):
    B, T, C = x.shape
    q, k, v = self.qkv(x).chunk(3, dim=-1)                             # 1. Q, K, V 뽑기
    q = q.view(B, T, self.n_head, self.head_dim).transpose(1, 2)       # 2. 헤드로 분할
    k = k.view(B, T, self.n_head, self.head_dim).transpose(1, 2)
    v = v.view(B, T, self.n_head, self.head_dim).transpose(1, 2)
    att = (q @ k.transpose(-2, -1)) / (self.head_dim ** 0.5)           # 3. 스케일된 점수
    att = att.masked_fill(self.mask[:, :, :T, :T] == 0, float("-inf")) # 4. 인과 마스킹
    att = F.softmax(att, dim=-1)                                       # 5. 가중치로 변환
    att = self.attn_drop(att)
    y = att @ v                                                        # 6. 가중합 (B, n_head, T, head_dim)
    y = y.transpose(1, 2).contiguous().view(B, T, C)                   # 7. 헤드 이어붙이기
    return self.proj_drop(self.proj(y))                                # 8. 출력 사영
```

| 단계 | 형상 |
|---|---|
| x | (B, T, C) |
| qkv(x) | (B, T, 3C) |
| q, k, v (헤드 분할 후) | (B, n_head, T, head_dim) |
| att | (B, n_head, T, T) |
| att @ v | (B, n_head, T, head_dim) |
| 헤드 이어붙이기 | (B, T, C) |

- `att @ v` → 각 토큰이 중요하다고 판단한 다른 토큰들의 V를 가중합해서 새로운 표현을 만든다.
- `.contiguous()` → transpose 후 메모리 배치가 연속적이지 않아 `view`가 불가능하므로 연속 메모리로 다시 정렬
- `proj` → 여러 헤드에서 나온 정보를 합쳐 최종 출력으로 정리
- `dropout` → 모델이 특정 값에 너무 의존하지 않도록 학습 중 일부 값을 랜덤하게 0으로 만든다. (어텐션 가중치에 한 번, 출력에 한 번)
- 입력과 출력의 형상이 (B, T, C)로 같다 → 블록을 쌓을 수 있는 이유


## FFN(feed-forward network) 묶음을 위한 블록과 미니 GPT 설계 마무리
causal self attention - 입력 텐서를 여러 헤드로 나눠서 각 헤드에서 병렬로 어텐션을 계산하고, 그 결과를 이어붙이고 출력  
어텐션이라는 개념 덕분에 시퀀스 안에 각 위치가 다른 위치의 정보를 원하는 대로 끌어올 수 있다.
하지만, 아직 충분하지 않다.
'Attention은 어느 위치의 정보를 얼마나 참고할까'를 결정하는 연산인데, 서로 다른 위치의 정보를 섞는 역할을 한다.
하지만, 그 섞인 정보를 각 위치에 더 깊이 가공해주는 단계가 빠져있다. 이 부분을 담당하는 것이 FFN이라는 관점이다.

> FFN이라는 관점과 어텐션을 하나로 묶은 단위가 트랜스포머 블록이고 이 블록을 여러 개 쌓아가면서, 모델의 깊이를 만드는 것이다.

### FFN
- 어텐션 = 위치 `간` 정보 교환, FFN = 위치 `별` 정보 가공
- FFN은 위치별로 `독립적`으로 적용된다. 모든 위치가 똑같은 FFN을 거치지만 서로 영향을 주지 않고 각자 처리된다.
- 구조: 차원을 4배로 넓힌다 → GELU(비선형 활성화 함수) → 원래 크기로 줄인다 → dropout
  - 4배 근거: 원조 트랜스포머 논문(512 → 2048)부터 이어진 관례. 넓은 공간에서 특징을 더 다양하게 조합한 뒤 다시 압축한다.
  - GELU 근거: ReLU처럼 0에서 꺾이지 않고 부드럽게 변해 음수 입력에도 작은 기울기가 남는다. GPT-2, BERT가 사용한 활성화 함수다.

```python
self.ffn = nn.Sequential(
    nn.Linear(n_embd, 4 * n_embd),   # 128 -> 512 확장
    nn.GELU(),                       # 비선형성 추가
    nn.Linear(4 * n_embd, n_embd),   # 512 -> 128 축소
    nn.Dropout(dropout),
)
```
> 비선형 함수가 없으면 Linear 두 개는 결국 Linear 하나와 같다. GELU가 있어야 복잡한 패턴을 표현할 수 있다.

### 잔차 연결과 레이어 정규화
블록이 깊게 쌓일수록 학습이 불안정해질 수 있다. 이를 다루기 위해 두 가지 기법이 함께한다.

- 잔차 연결(residual connection): `x = x + sublayer(x)`
  - 입력을 통째로 새로 만드는 대신, 원래 입력은 유지하면서 필요한 변화량만 더한다.
  - 역전파 때 기울기가 `+` 경로를 따라 그대로 흘러가므로 블록이 여러 개여도 학습이 안정적이고 빠르다.
- 레이어 정규화(LayerNorm)
  - 각 위치의 벡터를 평균 0, 분산 1에 가깝게 정규화
  - `사전 정규화(Pre-LN)`: 서브레이어에 입력을 넘기기 전에 먼저 정규화를 적용한다. (원조 트랜스포머의 Post-LN보다 학습이 안정적)

```python
class TransformerBlock(nn.Module):
    def __init__(self, n_embd, n_head, block_size, dropout=0.0):
        super().__init__()
        self.ln1 = nn.LayerNorm(n_embd)
        self.attn = CausalSelfAttention(n_embd, n_head, block_size, dropout)
        self.ln2 = nn.LayerNorm(n_embd)
        self.ffn = nn.Sequential(...)

    def forward(self, x):
        x = x + self.attn(self.ln1(x))   # 위치 간 정보 섞기
        x = x + self.ffn(self.ln2(x))    # 위치별 정보 가공
        return x                         # (B, T, n_embd) 그대로
```

> 어텐션이 위치 간의 정보를 섞어주고 FFN이 각 위치에서 그 정보를 가공하는 두 단계가 잔차 연결과 정규화로 묶인다.


## 미니 GPT의 네 가지 구성 요소
1. 입력 표현을 만드는 임베딩 층 -> (B, T, n_embd) 텐서를 만든다. 
   - 각 위치의 벡터 안에 토큰의 정체(이것이 무슨 토큰인지)와 위치 정보가 담긴다.
2. 트랜스포머 블록을 네 번 반복
   - 여기서는 레이어를 4로 잡아서 4번 반복한다.
   - 같은 구조의 블록이 4번 쌓이고 각 블록은 서로 독립적인 파라미터를 가진다.
3. 최종 LayerNorm -> ln_f (f : final)
   - 모든 블록을 통과한 텐서에 마지막으로 정규화를 한 번 더 한다.
   - Pre-LN 구조에서는 마지막 블록의 출력이 정규화되지 않은 채 나오기 때문에 필요하다.
4. 출력 헤드 -> nn.Linear(n_embd, vocab_size, bias=False)
   - 각 위치의 n_embd 차원 벡터를 어휘 크기만큼의 차원으로 사영한다.
   - 결과 텐서의 각 위치에는 어휘에 속한 모든 문자에 대한 점수(logit) 개념이 들어간다.

-> 크로스 엔트로피 손실을 사용, 바이어스는 사용하지 않는다. (GPT 계열의 관례)
- 크로스 엔트로피 근거: 손실 = -log(정답 토큰의 확률). 정답 확률이 1에 가까우면 0, 낮을수록 커진다. "정답 토큰의 확률을 높인다"는 학습 목표를 그대로 수식으로 옮긴 것이다.
- 바이어스 미사용 근거: 바로 앞의 LayerNorm이 이미 학습 가능한 이동값(β)을 가지고 있어 바이어스를 더해도 역할이 겹친다. 빼도 성능 차이가 거의 없고 파라미터만 줄어든다. (qkv, proj의 `bias=False`도 같은 이유)

### 하이퍼파라미터
```python
class MiniGPT(nn.Module):
    def __init__(self, vocab_size, n_embd=128, n_head=4, n_layer=4, block_size=128, dropout=0.0):
```
| 이름 | 값 | 의미 |
|---|---|---|
| vocab_size | 65 | 토큰 종류의 개수 |
| n_embd | 128 | 각 토큰을 표현할 벡터 차원 |
| n_head | 4 | 어텐션 헤드 개수 (헤드당 32차원) |
| n_layer | 4 | 트랜스포머 블록 개수 |
| block_size | 128 | 한 번에 볼 수 있는 최대 토큰 길이 |
| dropout | 0.0 | 랜덤하게 0으로 만들 비율 |

```python
self.blocks = nn.ModuleList([
    TransformerBlock(n_embd, n_head, block_size, dropout) for _ in range(n_layer)
])
```
> 파이썬 리스트가 아닌 `nn.ModuleList`로 감싸야 PyTorch가 내부 파라미터를 인식해 학습 대상에 포함한다.

### forward - 학습과 손실
```python
def forward(self, idx, targets=None):
    B, T = idx.shape
    pos = torch.arange(T, device=idx.device)
    x = self.tok_emb(idx) + self.pos_emb(pos)[None, :, :]   # (B, T, n_embd)
    for block in self.blocks:
        x = block(x)                                         # (B, T, n_embd)
    x = self.ln_f(x)
    logits = self.head(x)                                    # (B, T, vocab_size)

    loss = None
    if targets is not None:
        loss = F.cross_entropy(logits.view(-1, logits.size(-1)), targets.view(-1))
    return logits, loss
```
- `targets`가 있으면(학습) 손실 계산, 없으면(생성/추론) logits만 반환
- `F.cross_entropy`는 입력을 (N, C) 형태로 받는다. (N: 예측 개수, C: 클래스 개수)
  - logits: (B, T, vocab_size) → (B*T, vocab_size)
  - targets: (B, T) → (B*T,)
  - 32개 시퀀스 x 128개 위치 = 4,096개의 다음 토큰 예측 문제를 한 번에 채점
- logits는 softmax를 적용하지 않은 값이다. `cross_entropy` 내부에서 softmax(log-softmax)까지 처리한다.
- 인과 마스킹 덕분에 위치 t의 벡터는 0 ~ t번 위치만 보고 만들어진다. 미래 위치는 어텐션 가중치가 0이라 영향을 주지 않는다. → `자기회귀(autoregressive)` 성질

> 학습 전 기대 손실: 65개 중 무작위로 고르는 수준이면 -ln(1/65) ≈ 4.17. 학습이 진행될수록 이 값에서 내려가야 한다.

### generate - 자기회귀 생성
```python
@torch.no_grad()
def generate(self, idx, max_new_tokens, temperature=1.0, top_k=None):
    for _ in range(max_new_tokens):
        idx_cond = idx[:, -self.block_size:]                     # 1. 최근 block_size개만 남긴다
        logits, _ = self(idx_cond)                               # 2. (B, T_cond, vocab_size)
        logits = logits[:, -1, :] / max(temperature, 1e-8)       # 3. 마지막 위치만 -> (B, vocab_size)
        if top_k is not None:
            v, _ = torch.topk(logits, top_k)
            logits[logits < v[:, [-1]]] = float("-inf")          # 4. 상위 k개 외에는 제외
        probs = F.softmax(logits, dim=-1)                        # 5. 확률 분포로
        next_id = torch.multinomial(probs, num_samples=1)        # 6. 확률에 따라 하나 샘플링
        idx = torch.cat([idx, next_id], dim=1)                   # 7. 뒤에 붙이고 반복
    return idx
```
- `@torch.no_grad()` → 생성할 때는 학습하지 않으므로 기울기 계산을 끈다. 메모리를 아끼고 속도가 빨라진다.
- `idx[:, -self.block_size:]` → 위치 임베딩이 block_size까지만 있으므로 문맥 창을 넘는 앞부분은 잘라낸다.
- 필요한 것은 "입력의 마지막 다음에 올 토큰"이므로 마지막 위치의 logits만 사용한다.
- `temperature`
  - 낮으면(< 1) 분포가 뾰족해져 확률 높은 토큰만 고른다 → 보수적, 반복적
  - 높으면(> 1) 분포가 평평해져 다양한 토큰을 고른다 → 창의적이지만 엉뚱해질 수 있음
- `top_k` → 상위 k개 후보만 남겨 말이 안 되는 저확률 토큰을 원천 차단
- `multinomial` → 가장 높은 것만 고르는(argmax) 대신 확률에 비례해 뽑는다. 같은 입력에도 매번 다른 문장이 나온다.

### 파라미터 수
```python
m = MiniGPT(65)
print(f"파라미터 수 {sum(p.numel() for p in m.parameters()):,}")
# 파라미터 수 824,320
```

| 구성 요소 | 계산 | 파라미터 |
|---|---|---|
| 토큰 임베딩 | 65 x 128 | 8,320 |
| 위치 임베딩 | 128 x 128 | 16,384 |
| 블록 1개 - LayerNorm x 2 | 2 x (128 + 128) | 512 |
| 블록 1개 - qkv | 128 x 384 | 49,152 |
| 블록 1개 - proj | 128 x 128 | 16,384 |
| 블록 1개 - FFN 확장 | 128 x 512 + 512 | 66,048 |
| 블록 1개 - FFN 축소 | 512 x 128 + 128 | 65,664 |
| 블록 4개 합계 | 197,760 x 4 | 791,040 |
| 최종 LayerNorm | 128 + 128 | 256 |
| 출력 헤드 | 128 x 65 | 8,320 |
| **합계** | | **824,320** |

- 파라미터의 약 96%가 트랜스포머 블록에 있고, 그중 2/3가 FFN이다.
- 약 82만 개. llama3.2(1B/3B)는 10억 ~ 30억 개 → 수천 배 차이
- 구조(임베딩 → 블록 x N → LayerNorm → 출력 헤드)는 같고, n_embd, n_layer, n_head, block_size, 어휘 크기를 키운 것이 실제 LLM이다. → "원리는 같고 규모가 다르다"
