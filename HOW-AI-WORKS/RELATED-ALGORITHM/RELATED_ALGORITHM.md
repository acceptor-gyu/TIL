# HOW-AI-WORKS 관련 알고리즘 문제 (LeetCode)

미니 GPT, 문장 임베딩(BGE-M3) 등을 구현하면서 사용한 로직과 **같은 구조**를 가진 LeetCode 문제를 정리한다.  
각 문제마다 실제 코드의 **어디에서 쓰였는지**, **무엇이 연결되는지**를 함께 적었다.

- 🔒 : LeetCode Premium(유료) 문제
- ⭐ : 코드와 거의 1:1로 대응되어 먼저 풀어보면 좋은 문제
- 코드 경로는 `how-ai-works/` 기준

## 한눈에 보기

| 영역 | 문제 | 난이도 | 사용되는 곳 |
|---|---|---|---|
| 벡터 / 거리 | [973. K Closest Points to Origin](https://leetcode.com/problems/k-closest-points-to-origin/) | Medium | 임베딩 검색 top-k |
| | [1779. Find Nearest Point That Has the Same X or Y Coordinate](https://leetcode.com/problems/find-nearest-point-that-has-the-same-x-or-y-coordinate/) | Easy | 거리 측정 (맨해튼) |
| | [1570. Dot Product of Two Sparse Vectors](https://leetcode.com/problems/dot-product-of-two-sparse-vectors/) 🔒 | Medium | `similarity.ts`의 `dot` |
| | [547. Number of Provinces](https://leetcode.com/problems/number-of-provinces/) | Medium | 유사도 행렬로 군집 찾기 |
| | [1584. Min Cost to Connect All Points](https://leetcode.com/problems/min-cost-to-connect-all-points/) | Medium | 거리 기반 군집화 |
| 토크나이저 | [535. Encode and Decode TinyURL](https://leetcode.com/problems/encode-and-decode-tinyurl/) | Medium | `stoi` / `itos` |
| | [271. Encode and Decode Strings](https://leetcode.com/problems/encode-and-decode-strings/) 🔒 | Medium | `encode` / `decode` 라운드트립 |
| | [643. Maximum Average Subarray I](https://leetcode.com/problems/maximum-average-subarray-i/) | Easy | `get_batch`의 고정 길이 창 |
| 트랜스포머 | [1480. Running Sum of 1d Array](https://leetcode.com/problems/running-sum-of-1d-array/) | Easy | 인과 마스크의 의미 |
| | [303. Range Sum Query - Immutable](https://leetcode.com/problems/range-sum-query-immutable/) | Easy | 인과 마스크의 의미 |
| | [118. Pascal's Triangle](https://leetcode.com/problems/pascals-triangle/) | Easy | `torch.tril` 하삼각 구조 |
| | [867. Transpose Matrix](https://leetcode.com/problems/transpose-matrix/) | Easy | `k.transpose(-2, -1)` |
| | [311. Sparse Matrix Multiplication](https://leetcode.com/problems/sparse-matrix-multiplication/) 🔒 | Medium | `q @ kᵀ`, `emb @ emb.t()` |
| 생성 (샘플링) | ⭐ [528. Random Pick with Weight](https://leetcode.com/problems/random-pick-with-weight/) | Medium | `torch.multinomial` |
| | [215. Kth Largest Element in an Array](https://leetcode.com/problems/kth-largest-element-in-an-array/) | Medium | `generate`의 top-k 필터 |
| | [384. Shuffle an Array](https://leetcode.com/problems/shuffle-an-array/) | Medium | `get_batch`의 무작위 위치 |
| 학습 루프 | [346. Moving Average from Data Stream](https://leetcode.com/problems/moving-average-from-data-stream/) 🔒 | Easy | `estimate_loss` 평균 |
| | [297. Serialize and Deserialize Binary Tree](https://leetcode.com/problems/serialize-and-deserialize-binary-tree/) | Hard | 체크포인트 저장/복원 |
| BPE | ⭐ [393. UTF-8 Validation](https://leetcode.com/problems/utf-8-validation/) | Medium | 바이트 단위 BPE 시작점 |
| | [347. Top K Frequent Elements](https://leetcode.com/problems/top-k-frequent-elements/) | Medium | `get_stats` + 최빈 쌍 선택 |
| | [692. Top K Frequent Words](https://leetcode.com/problems/top-k-frequent-words/) | Medium | 빈도 동점 처리 |
| | ⭐ [443. String Compression](https://leetcode.com/problems/string-compression/) | Medium | `merge` |
| | [139. Word Break](https://leetcode.com/problems/word-break/) | Medium | 서브워드 분절 (Unigram) |
| | [208. Implement Trie (Prefix Tree)](https://leetcode.com/problems/implement-trie-prefix-tree/) | Medium | 서브워드 분절 (WordPiece) |
| 문장 임베딩 | [49. Group Anagrams](https://leetcode.com/problems/group-anagrams/) | Medium | `same` 라벨 마스크 |
| | [1572. Matrix Diagonal Sum](https://leetcode.com/problems/matrix-diagonal-sum/) | Easy | `self_mask = torch.eye(n)` |
| | [658. Find K Closest Elements](https://leetcode.com/problems/find-k-closest-elements/) | Medium | 질의 문장 top-3 검색 |

---

## 1. 벡터, 거리, 임베딩 (01 ~ 05)

### [973. K Closest Points to Origin](https://leetcode.com/problems/k-closest-points-to-origin/) · Medium
- **사용되는 곳**: 임베딩 검색 전반. `ch32. code/sentence_bert.py`의 평가 코드에서 질의 문장과 가장 가까운 문장 3개를 고르는 부분 (`torch.topk(scores, 3)`)
- **연결 포인트**: "기준점과의 거리(또는 유사도)를 전부 계산 → 가장 가까운 k개 선택"이라는 구조가 같다. 원점 대신 **질의 벡터**, 유클리드 거리 대신 **코사인 유사도**를 쓰면 그대로 벡터 검색이 된다.
- **풀면서 볼 것**: 정렬(O(n log n)) vs 힙(O(n log k)) vs Quickselect(평균 O(n)). 벡터 DB가 정확한 전수 검색 대신 근사 검색(ANN)을 쓰는 이유도 이 비용 차이에서 나온다.

### [1779. Find Nearest Point That Has the Same X or Y Coordinate](https://leetcode.com/problems/find-nearest-point-that-has-the-same-x-or-y-coordinate/) · Easy
- **사용되는 곳**: `02-DISTANCE-METRIC.md`의 거리 측정
- **연결 포인트**: 맨해튼 거리(L1)를 직접 계산하고 최소값을 찾는다. 유클리드(L2) 거리와 무엇이 다른지 비교해 보기 좋다.
  - 유효한 점은 x나 y 중 하나가 같아서 축 하나로만 떨어져 있다. 그래서 이 문제에서는 L1과 L2의 값이 같다.
- **풀이**: ✅ [`src/P1779_NearestValidPoint.java`](src/P1779_NearestValidPoint.java) · O(n) 한 번 순회, `>` 비교로 동점이면 작은 인덱스 유지

### [1570. Dot Product of Two Sparse Vectors](https://leetcode.com/problems/dot-product-of-two-sparse-vectors/) 🔒 · Medium
- **사용되는 곳**: `ch05. vector-theory/similarity.ts`의 `dot()`, `cosineSimilarity()`
- **연결 포인트**: 내적 = 같은 위치끼리 곱해서 더하기. 대부분이 0인 **희소 벡터**는 0이 아닌 위치만 저장해서 계산한다.
  - 우리가 만든 임베딩은 대부분 값이 0이 아닌 **밀집(dense) 벡터**이고, bge-m3의 sparse 모드나 BM25 같은 키워드 검색이 **희소 벡터**다.

### [547. Number of Provinces](https://leetcode.com/problems/number-of-provinces/) · Medium
- **사용되는 곳**: `04-SENTENCE-EMBEDDING.md`의 군집 형성, BGE-M3 대조 학습 결과의 주제별 묶음
- **연결 포인트**: 문제의 `isConnected`(n×n 행렬)는 **유사도 행렬 `emb @ emb.t()`에서 기준값(예: 0.8)을 넘는 칸만 1로 바꾼 것**과 같다. 연결 요소(province)의 개수 = 의미상 묶이는 군집 수.
  - 학습 후 같은 주제 코사인이 0.987, 다른 주제가 -0.124였으니, 기준값 0.5로 연결하면 정확히 5개 군집(5개 주제)이 나온다.
- **풀면서 볼 것**: DFS / BFS / Union-Find 세 가지 방법.

### [1584. Min Cost to Connect All Points](https://leetcode.com/problems/min-cost-to-connect-all-points/) · Medium
- **사용되는 곳**: 거리 기반 군집화 (03 ~ 04 챕터)
- **연결 포인트**: 모든 점 쌍의 거리로 최소 신장 트리(MST)를 만든다. MST에서 **가장 긴 간선 k-1개를 끊으면 k개 군집**이 되는데, 이것이 계층적 군집화(single-linkage)와 같은 원리다.

---

## 2. 토크나이저와 데이터 (VOCAB / 미니 GPT)

### [535. Encode and Decode TinyURL](https://leetcode.com/problems/encode-and-decode-tinyurl/) · Medium
- **사용되는 곳**: `mini-gpt/data.py`의 `build_vocab` (`stoi`, `itos`)
- **연결 포인트**: 문자열 ↔ 번호를 **양방향 해시맵 두 개**로 관리한다. `stoi`(문자 → 번호)와 `itos`(번호 → 문자)가 서로 역함수여야 디코딩이 된다.

### [271. Encode and Decode Strings](https://leetcode.com/problems/encode-and-decode-strings/) 🔒 · Medium
- **사용되는 곳**: `mini-gpt/data.py`의 `encode` / `decode`, `ch30. code/bpe.py`의 `encode` / `decode`
- **연결 포인트**: `decode(encode(s)) == s`, 즉 **라운드트립에서 정보가 손실되면 안 된다**는 조건이 핵심이다. 바이트 단위 BPE가 어떤 문자열이든 손실 없이 복원할 수 있는 이유와 연결된다.

### [643. Maximum Average Subarray I](https://leetcode.com/problems/maximum-average-subarray-i/) · Easy
- **사용되는 곳**: `mini-gpt/data.py`의 `get_batch` (`data[i : i + block_size]`), `model.py`의 `generate` (`idx[:, -self.block_size:]`)
- **연결 포인트**: **길이가 고정된 창(window)**을 잘라 보는 방식이 같다. 모델은 한 번에 `block_size`(128) 토큰만 볼 수 있어서, 생성할 때도 항상 마지막 128개만 잘라서 넣는다.
- **차이점**: `get_batch`는 창을 한 칸씩 미는 것이 아니라 시작 위치를 무작위로 고른다.

---

## 3. 트랜스포머: 어텐션, 마스크, 행렬 (TRANSFORMER-BASED-LANGUAGE-MODEL)

### [1480. Running Sum of 1d Array](https://leetcode.com/problems/running-sum-of-1d-array/) · Easy
- **사용되는 곳**: `mini-gpt/model.py`의 `CausalSelfAttention` (인과 마스크)
- **연결 포인트**: `result[i] = nums[0] + ... + nums[i]`처럼 **i번째 결과는 0~i번째 값만 사용한다.** 인과 마스크를 씌운 어텐션도 i번째 토큰이 0~i번째 토큰만 보고 섞는다.
  - 차이는 단순 합이 아니라 softmax로 구한 **가중치 평균**이라는 점뿐이다. 모든 가중치가 같다면 누적 평균이 된다.
- **풀이**: ✅ [`src/P1480_RunningSum.java`](src/P1480_RunningSum.java) · `answer[i] = answer[i - 1] + nums[i]`로 바로 앞 결과 재사용, 시간 O(n) · 공간 O(n) (제자리 풀이는 추가 공간 O(1)), `tril(ones) @ x`와 같은 결과인지 확인

### [303. Range Sum Query - Immutable](https://leetcode.com/problems/range-sum-query-immutable/) · Easy
- **사용되는 곳**: 인과 마스크의 의미, `528. Random Pick with Weight`의 준비 단계
- **연결 포인트**: 누적합(prefix sum)을 미리 만들어 두는 패턴. "앞에서부터 쌓인 정보만 사용한다"는 관점이 인과 모델과 같다.
- **풀이**: ✅ [`src/P303_RangeSumQuery.java`](src/P303_RangeSumQuery.java) · 길이 n+1 누적합(`prefix[0] = 0`), `sumRange = prefix[right+1] - prefix[left]`로 질의 O(1)

### [118. Pascal's Triangle](https://leetcode.com/problems/pascals-triangle/) · Easy
- **사용되는 곳**: `mini-gpt/model.py`의 `torch.tril(torch.ones(block_size, block_size))`
- **연결 포인트**: i번째 행에 i+1개의 값이 있는 **하삼각 구조**다. `tril` 마스크도 i번째 행은 0~i번 열만 1이고 나머지는 0(→ `-inf`)이다. 2차원 배열에서 `j <= i` 조건으로 순회하는 연습이 된다.

### [867. Transpose Matrix](https://leetcode.com/problems/transpose-matrix/) · Easy
- **사용되는 곳**: 어텐션 점수 `q @ k.transpose(-2, -1)`, 문장 유사도 `emb @ emb.t()`
- **연결 포인트**: (T, d) 행렬끼리 내적하려면 한쪽을 (d, T)로 뒤집어야 (T, T) 점수표가 나온다. 전치가 행과 열의 인덱스를 바꾸는 것이라는 걸 직접 구현해 본다.

### [311. Sparse Matrix Multiplication](https://leetcode.com/problems/sparse-matrix-multiplication/) 🔒 · Medium
- **사용되는 곳**: 어텐션 점수 계산, `att @ v`, `info_nce`의 `emb @ emb.t()`
- **연결 포인트**: 행렬 곱을 3중 반복문으로 직접 구현한다. `result[i][j]` = i번째 행과 j번째 열의 **내적**이라는 것을 손으로 확인하면, 어텐션 점수표의 각 칸이 "토큰 i의 질문(q)과 토큰 j의 키(k)의 내적"이라는 의미가 명확해진다.

---

## 4. 생성: 샘플링 (generate.py)

### ⭐ [528. Random Pick with Weight](https://leetcode.com/problems/random-pick-with-weight/) · Medium
- **사용되는 곳**: `mini-gpt/model.py`의 `generate` → `torch.multinomial(probs, num_samples=1)`
- **연결 포인트**: **사실상 같은 문제다.** 가중치 `w = [1, 3]`이면 인덱스 0을 1/4, 인덱스 1을 3/4 확률로 뽑는다. `multinomial`도 softmax로 구한 확률 분포에서 토큰 번호 하나를 뽑는다.
- **풀이 구조**: 누적합(1480, 303) → 0 ~ 합계 사이 난수 → 이진 탐색으로 구간 찾기
- **풀이**: ✅ [`src/P528_RandomPickWithWeight.java`](src/P528_RandomPickWithWeight.java) · 누적합 = 구간 끝점, `prefix[i] >= r`인 가장 작은 i를 lower bound로 찾기, 생성 O(n) · 뽑기 O(log n)
- **함께 볼 것**: temperature는 이 가중치들을 나누기 전에 조절하는 것이다. 온도가 낮으면 큰 가중치가 더 커져서 greedy(argmax)에 가까워지고, 높으면 가중치가 평평해져서 무작위에 가까워진다.

### [215. Kth Largest Element in an Array](https://leetcode.com/problems/kth-largest-element-in-an-array/) · Medium
- **사용되는 곳**: `mini-gpt/model.py`의 `generate` top-k 필터
  ```python
  v, _ = torch.topk(logits, top_k)
  logits[logits < v[:, [-1]]] = float("-inf")
  ```
- **연결 포인트**: `v[:, [-1]]`이 바로 **k번째로 큰 값**이다. 이 값보다 작은 로짓을 전부 `-inf`로 바꿔 softmax 후 확률 0으로 만든다. 결국 "k번째로 큰 원소 찾기" 문제다.
- **풀면서 볼 것**: 최소 힙(크기 k) / Quickselect

### [384. Shuffle an Array](https://leetcode.com/problems/shuffle-an-array/) · Medium
- **사용되는 곳**: `mini-gpt/data.py`의 `get_batch` (`torch.randint`), `torch.manual_seed(1337)`
- **연결 포인트**: 무작위성을 코드로 다루는 연습. 시드를 고정하면 같은 난수열이 나와 실험을 재현할 수 있다.
- **차이점**: 384(Fisher-Yates)는 **비복원 추출**(순열)이고, `get_batch`의 `randint`는 **복원 추출**이라 같은 시작 위치가 여러 번 뽑힐 수 있다. 데이터가 100만 자 이상이라 중복이 거의 없어서 문제되지 않는다.

---

## 5. 학습 루프 (AI-TRAINING-LOOP)

### [346. Moving Average from Data Stream](https://leetcode.com/problems/moving-average-from-data-stream/) 🔒 · Easy
- **사용되는 곳**: `mini-gpt/train.py`의 `estimate_loss` (`EVAL_BATCHES = 20`개 배치의 손실 평균)
- **연결 포인트**: 값 하나는 노이즈가 크니 **여러 값을 평균내서 흐름을 본다**는 아이디어가 같다. 배치가 무작위라 손실 하나만 보면 흔들리기 때문에 20번 평균을 낸다.
- **차이점**: `estimate_loss`는 매번 새로 20개를 뽑아 평균내는 것이고, 346은 최근 N개를 유지하며 미는 이동 평균이다. 학습 로그 그래프를 부드럽게 그릴 때 쓰는 smoothing이 346 쪽에 가깝다.

### [297. Serialize and Deserialize Binary Tree](https://leetcode.com/problems/serialize-and-deserialize-binary-tree/) · Hard
- **사용되는 곳**: `mini-gpt/train.py`의 `torch.save({...})`, `generate.py`의 `torch.load` → `MiniGPT(len(chars), cfg["n_embd"], ...)` → `load_state_dict`
- **연결 포인트**: **값만 저장하면 복원할 수 없고, 구조도 함께 저장해야 한다**는 점이 같다.
  - 체크포인트에 `state_dict`(값)만 있으면 어떤 모양의 모델에 넣을지 모른다. 그래서 `config`(구조)와 `chars`(어휘)를 같이 저장한다.
  - 트리도 값만 나열하면 모양을 복원할 수 없어서 `null` 같은 구조 정보를 함께 직렬화한다.

---

## 6. BPE 토큰화 (BGE-M3 앞부분, ch30)

### ⭐ [393. UTF-8 Validation](https://leetcode.com/problems/utf-8-validation/) · Medium
- **사용되는 곳**: `ch30. code/bpe.py`의 `train_bpe` / `encode` 시작 부분 (`list(text.encode("utf-8"))`), `decode`의 `errors="replace"`
- **연결 포인트**: 바이트 단위 BPE는 텍스트를 **UTF-8 바이트(0~255)**로 바꾸는 것에서 시작한다. 이 문제를 풀면 다음을 직접 확인할 수 있다.
  - 영어 한 글자 = 1바이트(`0xxxxxxx`), 한글 한 글자 = 3바이트(`1110xxxx 10xxxxxx 10xxxxxx`)
  - 그래서 학습 데이터가 영어뿐이면 한글 7글자 + 공백이 22바이트 → 22토큰으로 전혀 압축되지 않았다.
  - 토큰을 중간에서 자르면 바이트가 깨진 UTF-8이 될 수 있어서 `decode`에 `errors="replace"`가 필요하다.
- **풀이**: ✅ [`src/P393_UTF8Validation.java`](src/P393_UTF8Validation.java) · 남은 이어지는 바이트 수 `remain` 하나로 한 번 훑기, 시프트(`>> 7/5/4/3`)로 첫 바이트 패턴 판별, `>> 6`으로 `10xxxxxx` 확인, 끝에서 `remain == 0`으로 잘린 문자 검출, 시간 O(n) · 공간 O(1)

### [347. Top K Frequent Elements](https://leetcode.com/problems/top-k-frequent-elements/) · Medium
- **사용되는 곳**: `ch30. code/bpe.py`의 `get_stats` + `train_bpe`의 `max(stats, key=stats.get)`
- **연결 포인트**: `Counter`로 빈도를 세고 가장 많이 나온 것을 고른다. BPE 학습은 이 과정을 병합할 때마다 반복하는 것이다(k = 1을 `num_merges`번).
- **차이점**: `get_stats`는 원소 하나가 아니라 **인접한 두 원소의 쌍** `zip(ids, ids[1:])`을 센다.

### [692. Top K Frequent Words](https://leetcode.com/problems/top-k-frequent-words/) · Medium
- **사용되는 곳**: BPE 학습에서 빈도가 같은 쌍이 여러 개일 때
- **연결 포인트**: 빈도가 같으면 사전순으로 고르라는 **동점 처리 규칙**이 있다. 우리 코드의 `max`는 동점이면 먼저 나온 쌍을 고르는데, 이 규칙이 바뀌면 병합 순서와 어휘가 달라진다. 토크나이저는 이 규칙까지 같아야 같은 결과를 낸다.

### ⭐ [443. String Compression](https://leetcode.com/problems/string-compression/) · Medium
- **사용되는 곳**: `ch30. code/bpe.py`의 `merge`
  ```python
  while i < len(ids):
      if i < len(ids) - 1 and ids[i] == pair[0] and ids[i + 1] == pair[1]:
          out.append(idx); i += 2
      else:
          out.append(ids[i]); i += 1
  ```
- **연결 포인트**: 배열을 **앞에서부터 한 번 훑으면서** 패턴이 맞으면 압축해서 넣고 포인터를 여러 칸 건너뛰는 구조가 같다. 443은 같은 문자의 연속을 `문자+개수`로, `merge`는 특정 쌍을 새 토큰 번호 하나로 압축한다.
- **풀면서 볼 것**: 443은 제자리(in-place) 투 포인터로 풀어야 한다. `merge`는 새 리스트 `out`을 만들지만, 읽는 포인터 `i`와 쓰는 위치를 분리한다는 생각은 같다.
- **풀이**: ✅ [`src/P443_StringCompression.java`](src/P443_StringCompression.java) · reader로 그룹 끝까지 세고 writer로 `문자 + 개수`를 앞에서부터 덮어쓰기, `count > 1`일 때만 개수를 자릿수별로 기록, 시간 O(n) · 공간 O(1)

### [139. Word Break](https://leetcode.com/problems/word-break/) · Medium
- **사용되는 곳**: 우리 코드에는 없음. 실제 bge-m3(XLM-RoBERTa)의 **SentencePiece Unigram** 토크나이저
- **연결 포인트**: "사전에 있는 조각들로 문자열을 나눌 수 있는가"를 DP로 푼다. Unigram 토크나이저는 여기서 한 단계 더 나아가, 가능한 분절 중 **확률이 가장 높은 분절**을 DP(Viterbi)로 고른다.
- **BPE와 비교**: BPE는 학습된 병합 순서대로 붙여 나가고(`encode`의 `min(stats, key=merges.get)`), Unigram은 가능한 모든 분절 중 최적을 고른다.

### [208. Implement Trie (Prefix Tree)](https://leetcode.com/problems/implement-trie-prefix-tree/) · Medium
- **사용되는 곳**: 우리 코드에는 없음. BERT의 **WordPiece** 토크나이저
- **연결 포인트**: WordPiece는 단어 앞에서부터 **어휘에 있는 가장 긴 조각**을 떼어 내는 방식(greedy longest match)이다. 어휘가 수만 개일 때 이 "가장 긴 접두사 찾기"를 빠르게 하는 자료구조가 트라이다.

---

## 7. 문장 임베딩과 대조 학습 (BGE-M3 뒷부분, ch31 ~ ch32)

### [49. Group Anagrams](https://leetcode.com/problems/group-anagrams/) · Medium
- **사용되는 곳**: `ch32. code/sentence_bert.py`의 `info_nce`와 평가 코드
  ```python
  same = (labels[:, None] == labels[None, :]) & ~self_mask
  ```
- **연결 포인트**: **같은 키를 가진 것끼리 묶는다.** 49는 정렬한 문자열을 키로, 우리 코드는 주제 라벨을 키로 쓴다. `same` 행렬의 (i, j)가 True라는 것은 "i와 j가 같은 그룹"이라는 뜻이고, 이 칸들이 InfoNCE의 positive가 된다.
- **차이점**: 49는 해시맵으로 O(n)에 묶고, `same`은 n×n 쌍을 전부 비교(O(n²))한다. 배치 안의 모든 쌍 점수가 손실 계산에 필요하기 때문이다.

### [1572. Matrix Diagonal Sum](https://leetcode.com/problems/matrix-diagonal-sum/) · Easy
- **사용되는 곳**: `ch32. code/sentence_bert.py`의 `self_mask = torch.eye(n)` → `sim.masked_fill(self_mask, -1e9)`, 평가 코드의 `sim[same & ~eye]`
- **연결 포인트**: n×n 행렬에서 **대각선(i == j) 칸을 골라내는 것**이 같다. 유사도 행렬의 대각선은 자기 자신과의 코사인(항상 1)이라 의미가 없으므로 제외한다.
  - 학습에서는 `-1e9`로 지우고, 평가에서는 `~eye`로 빼서 같은 주제 쌍 150개만 평균낸다.

### [658. Find K Closest Elements](https://leetcode.com/problems/find-k-closest-elements/) · Medium
- **사용되는 곳**: `ch32. code/sentence_bert.py` 평가 코드의 검색 부분
  ```python
  scores = sim[q].clone()
  scores[q] = -1                       # 자기 자신 제외
  top = torch.topk(scores, 3).indices  # 가장 가까운 3개
  ```
- **연결 포인트**: 기준값(질의)과 가장 가까운 k개를 찾는다. 973이 2차원 점이라면, 658은 **정렬된 1차원 배열**에서 이진 탐색 + 투 포인터로 범위를 좁힌다.
  - 벡터 DB가 인덱스(정렬, 트리, 그래프)를 미리 만들어 두고 전체를 다 비교하지 않으려는 이유와 연결된다.

---

## LeetCode로 연습할 수 없는 부분

다음 로직은 알고리즘보다 **수치 계산과 미분**이 핵심이라 대응되는 LeetCode 문제가 없다. NumPy로 직접 구현해 보는 편이 맞다.

| 로직 | 사용되는 곳 | 직접 구현해 볼 것 |
|---|---|---|
| softmax / logsumexp | 어텐션, `cross_entropy`, `info_nce` | 최댓값을 빼고 계산해 오버플로가 안 나는지 확인 |
| 역전파 (`loss.backward()`) | `train.py`, ch32 학습 루프 | 작은 2층 MLP의 기울기를 손으로 계산 |
| LayerNorm | `TransformerBlock`, `ln_f` | 평균 0, 분산 1로 바꾸는 과정 |
| AdamW | `torch.optim.AdamW` | 모멘텀과 적응형 학습률 업데이트 식 |
| L2 정규화 + 마스크 평균 풀링 | `MiniSBERT.forward` | 패딩을 제외한 평균과 `F.normalize` |

### LeetCode 대신 연습할 수 있는 곳

이 부분은 정답이 하나로 정해진 알고리즘 문제가 아니다. 그래서 **직접 구현한 뒤 PyTorch 결과와 숫자를 비교**하는 방식이 가장 잘 맞는다.

#### 1. LeetCode와 비슷한 문제 풀이 사이트

| 플랫폼 | 특징 | 연습할 수 있는 항목 |
|---|---|---|
| [Deep-ML](https://www.deep-ml.com/) | LeetCode처럼 문제를 풀고 채점받는 ML 문제 사이트. NumPy로 구현한다 | softmax, LayerNorm, Adam, 역전파(단일 뉴런), self-attention |
| TorchLeet (GitHub) | PyTorch로 구현하는 문제 모음. 쉬운 것부터 LLM 부품까지 있다 | attention, 정규화, 학습 루프 |
| [Tensor Puzzles](https://github.com/srush/Tensor-Puzzles) | 반복문 없이 브로드캐스팅만으로 함수를 만드는 퍼즐 | `labels[:, None] == labels[None, :]`, 마스크, 평균 풀링 |
| [Autodiff Puzzles](https://github.com/srush/Autodiff-Puzzles) | 여러 함수의 도함수를 직접 구하고 자동으로 검증한다 | 역전파 |

#### 2. 강의 과제 (자동 검증 코드가 함께 있음)

- **Karpathy, "Neural Networks: Zero to Hero"**
  - `micrograd` 편: 자동 미분 엔진을 직접 만든다. `loss.backward()`가 내부에서 무엇을 하는지 알 수 있다.
  - `makemore Part 4: Becoming a Backprop Ninja`: cross-entropy와 정규화 층 등의 기울기를 손으로 구하고 PyTorch 결과와 비교한다. 위 표의 "작은 2층 MLP의 기울기를 손으로 계산"과 사실상 같은 과제다.
  - 마지막 편의 nanoGPT는 `mini-gpt`와 구조가 거의 같아서 비교하며 보기 좋다.
- **Stanford CS231n 과제 1 ~ 2**: softmax 손실, 2층 신경망, BatchNorm/LayerNorm의 forward와 backward를 NumPy로 구현하고, gradient check(수치 미분과 비교)로 맞는지 확인한다.
- **Stanford CS336 (Language Modeling from Scratch) 과제 1**: BPE 토크나이저, softmax, cross-entropy, RMSNorm, AdamW, 트랜스포머를 직접 만들고 미리 준비된 테스트(`pytest`)로 채점한다. ch30의 BPE부터 미니 GPT까지 이 저장소의 흐름과 가장 많이 겹친다.

#### 3. 혼자 연습하는 방법: PyTorch를 정답지로 쓰기

```python
import numpy as np, torch

# 1) softmax: 큰 값에서도 오버플로가 나지 않는지
def softmax(x):
    x = x - x.max(axis=-1, keepdims=True)   # 최댓값 빼기
    e = np.exp(x)
    return e / e.sum(axis=-1, keepdims=True)

x = np.array([[1000., 1001., 1002.]])
assert np.allclose(softmax(x), torch.softmax(torch.tensor(x), -1).numpy())

# 2) 마스크 평균 풀링 + L2 정규화 (MiniSBERT.forward)
def pool(h, mask):                           # h: (B, T, D), mask: (B, T)
    m = mask[..., None]
    v = (h * m).sum(1) / m.sum(1)            # 패딩을 제외한 평균
    return v / np.linalg.norm(v, axis=-1, keepdims=True)

# 3) 역전파: 직접 구한 기울기 vs autograd
#    torch.autograd.gradcheck 또는 수치 미분 (f(x + h) - f(x - h)) / 2h 와 비교
```

| 로직 | 정답 비교 대상 | 꼭 확인할 것 |
|---|---|---|
| softmax / logsumexp | `torch.softmax`, `torch.logsumexp` | 입력에 1000 같은 큰 값이 있어도 `nan`이 나오지 않는지 |
| 역전파 | `loss.backward()` 후 `.grad` | 수치 미분과의 상대 오차가 충분히 작은지 (1e-6 이하) |
| LayerNorm | `nn.LayerNorm` | 출력의 평균이 0, 분산이 1인지, `eps`를 더하는 위치 |
| AdamW | `torch.optim.AdamW` 한 단계 | 편향 보정, weight decay가 기울기와 **분리**되어 적용되는지 (Adam + L2와의 차이) |
| 마스크 평균 풀링 | `MiniSBERT.forward` | 패딩 길이를 바꿔도 결과가 같은지 |

#### 추천 순서

1. **Deep-ML**에서 softmax, LayerNorm, Adam 문제 몇 개 풀기
2. **micrograd → Backprop Ninja**로 역전파 이해하기
3. 여유가 있으면 **CS336 과제 1**로 BPE부터 AdamW까지 테스트로 확인하기

## 추천 풀이 순서

1. **⭐ 528 → 443 → 393**: 코드와 거의 같은 로직 (`multinomial`, `merge`, 바이트 단위 BPE)
2. **1480 → 118**: 인과 마스크를 알고리즘으로 이해하기
3. **973 → 215 → 658**: top-k와 임베딩 검색
4. **347 → 49 → 547**: 빈도 세기와 그룹화 (BPE, 대조 학습, 군집)
5. 여유가 있으면 **139, 208, 297**
