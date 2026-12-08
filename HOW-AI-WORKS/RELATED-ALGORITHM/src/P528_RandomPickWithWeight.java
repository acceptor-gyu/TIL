import java.util.*;

/**
 * 528. Random Pick with Weight · Medium
 * https://leetcode.com/problems/random-pick-with-weight/
 *
 * [문제]
 *   양의 정수 배열 w가 주어진다. w[i]는 인덱스 i의 가중치다.
 *   pickIndex()는 [0, w.length - 1] 중 인덱스 하나를 무작위로 반환하고,
 *   인덱스 i가 뽑힐 확률은 w[i] / sum(w)여야 한다.
 *     예) w = [1, 3] → 0은 1/4(25%), 1은 3/4(75%) 확률로 뽑힌다.
 *   결과가 무작위라 정해진 출력은 없다. 여러 번 호출했을 때 나오는 비율로 채점한다.
 *
 * [풀이] 누적합 + 이진 탐색 (lower bound)
 *   1) 가중치를 "막대의 길이"로 보고 한 줄로 이어 붙인다.
 *        w = [2, 1, 3, 4, 2]
 *        값:   1 2 | 3 | 4 5 6 | 7 8 9 10 | 11 12
 *        인덱스: 0 0 | 1 | 2 2 2 | 3 3 3 3  | 4  4
 *      1 ~ 12 중 하나를 균등하게 뽑으면, 인덱스 i가 차지한 칸 수가 w[i]이므로
 *      i가 뽑힐 확률은 w[i] / 12가 된다.
 *   2) 막대를 실제로 펼치면 메모리가 O(sum(w))다. 최악의 경우 10⁴ × 10⁵ = 10⁹칸이 된다.
 *      그래서 각 구간이 "어디서 끝나는지"만 저장한다. 그 끝점 배열이 누적합이다.
 *        prefix = [2, 3, 6, 10, 12]
 *   3) 1 ~ total 사이 난수 r을 뽑고, prefix[i] >= r인 가장 작은 i를 찾는다.
 *      가중치가 모두 양수라 prefix는 항상 오름차순이고, 그래서 이진 탐색을 쓸 수 있다.
 *        r = 8 → prefix[2] = 6 < 8, prefix[3] = 10 >= 8 → 인덱스 3 (구간 7 ~ 10)
 *        r = 6 → prefix[2] = 6 >= 6 → 인덱스 2 (구간 4 ~ 6의 마지막 칸)
 *   - 생성 O(n), pickIndex O(log n), 공간 O(n)
 *
 * [다른 방법과 비교]
 *   | 방법                  | 메모리        | pickIndex 1회 |
 *   | 인덱스를 w[i]번 복사  | O(sum(w))     | O(1)          |
 *   | 난수에서 w[i]씩 빼기  | O(1)          | O(n)          |
 *   | 누적합 + 이진 탐색    | O(n)          | O(log n)      |
 *
 * [AI 연결]
 *   mini-gpt/model.py의 generate → torch.multinomial(probs, num_samples=1)
 *   - softmax로 구한 다음 토큰 확률 분포가 w이고, 뽑힌 인덱스가 다음 토큰 번호다.
 *   - temperature는 softmax 전에 logits를 나눠서 이 가중치 분포를 뾰족하게(낮은 온도)
 *     또는 평평하게(높은 온도) 만든다.
 *   - 뽑는 분포는 같지만 구현은 다르다. torch.multinomial(num_samples=1)은
 *     누적합 대신 argmax(p_i / q_i), q_i ~ Exp(1) 방식으로 뽑는다.
 *   - 매 스텝 분포가 바뀌고 한 번만 뽑으므로, 이진 탐색의 이점은
 *     "같은 분포에서 여러 번 뽑을 때" 드러난다.
 *   - 확률은 실수지만 이 문제는 정수 가중치를 쓴다. 아래 예제 5의 [0.1, 0.6, 0.3] → [1, 6, 3]은
 *     설명을 위한 근사다.
 */
public class P528_RandomPickWithWeight {

    // ===== LeetCode 제출 영역 =====
    static class Solution {

        // prefix[i] = w[0] + ... + w[i] = 인덱스 i 구간의 끝점
        private final int[] prefix;
        private final Random random;

        public Solution(int[] w) {
            this(w, new Random());
        }

        // 테스트용: 시드를 고정한 Random을 넣으면 실행할 때마다 같은 결과가 나온다.
        Solution(int[] w, Random random) {
            this.random = random;
            prefix = new int[w.length];
            prefix[0] = w[0];                         // 첫 구간은 앞에 더할 값이 없다.
            for (int i = 1; i < w.length; i++) {
                prefix[i] = prefix[i - 1] + w[i];     // i까지의 합 = (i-1까지의 합) + w[i]
            }
        }

        public int pickIndex() {
            int total = prefix[prefix.length - 1];
            int r = random.nextInt(total) + 1;        // 1 ~ total 균등 난수
            return search(r);
        }

        // prefix[i] >= r을 만족하는 가장 작은 i (lower bound)
        int search(int r) {
            int low = 0;
            int high = prefix.length - 1;
            while (low < high) {
                int mid = (low + high) / 2;
                if (prefix[mid] < r) {
                    low = mid + 1;   // mid 구간은 r보다 앞에서 끝난다 → mid와 그 왼쪽은 답이 아니다.
                } else {
                    high = mid;       // mid 구간이 r을 포함할 수 있다 → mid를 버리지 않는다 (mid - 1이 아님).
                }
            }
            return low;              // 후보가 하나만 남으면 그것이 답이다.
        }
    }
    // ===========================

    public static void main(String[] args) {
        // 1) 이진 탐색: w = [2, 1, 3, 4, 2], prefix = [2, 3, 6, 10, 12]
        //    구간 → 0: 1~2, 1: 3, 2: 4~6, 3: 7~10, 4: 11~12
        Solution s = new Solution(new int[]{2, 1, 3, 4, 2});
        check(s.search(8), 3);    // 구간 안쪽
        check(s.search(6), 2);    // 구간 끝점과 같을 때 (조건이 <= 였다면 3이 나온다)
        check(s.search(7), 3);    // 구간 시작점
        check(s.search(1), 0);    // 가장 작은 값
        check(s.search(12), 4);   // 가장 큰 값
        check(s.search(3), 1);    // 가중치 1짜리 구간 (칸이 하나뿐)

        // 2) 모든 r(1 ~ total)을 한 번씩 넣으면 인덱스 i가 정확히 w[i]번 나와야 한다.
        //    → 균등 난수를 넣었을 때 확률이 w[i] / total이 된다는 뜻이다.
        int[] w = {2, 1, 3, 4, 2};
        int[] counts = new int[w.length];
        for (int r = 1; r <= 12; r++) {
            counts[s.search(r)]++;
        }
        check(Arrays.toString(counts), Arrays.toString(w));

        // 3) LeetCode 예제 1: 인덱스가 하나뿐이면 항상 0
        Solution one = new Solution(new int[]{1});
        check(one.pickIndex(), 0);

        // 4) LeetCode 예제 2: w = [1, 3]을 많이 뽑으면 비율이 25% : 75%에 가까워진다.
        //    시드를 고정해서 매번 같은 결과가 나오게 한다.
        Solution two = new Solution(new int[]{1, 3}, new Random(42));
        int trials = 100_000;
        int[] picked = new int[2];
        for (int i = 0; i < trials; i++) {
            picked[two.pickIndex()]++;
        }
        double ratio0 = (double) picked[0] / trials;
        double ratio1 = (double) picked[1] / trials;
        System.out.printf("w=[1, 3] 비율: 0 → %.4f (기대 0.25), 1 → %.4f (기대 0.75)%n", ratio0, ratio1);
        check(Math.abs(ratio0 - 0.25) < 0.01, true);
        check(Math.abs(ratio1 - 0.75) < 0.01, true);

        // 5) AI 연결: 다음 토큰 확률 분포에서 샘플링 (torch.multinomial과 같은 분포, 다른 구현)
        //    확률 [0.1, 0.6, 0.3]을 정수 가중치 [1, 6, 3]으로 바꿔서 뽑는다.
        String[] tokens = {"고양이", "강아지", "토끼"};
        Solution next = new Solution(new int[]{1, 6, 3}, new Random(7));
        int[] tokenCounts = new int[tokens.length];
        for (int i = 0; i < trials; i++) {
            tokenCounts[next.pickIndex()]++;
        }
        for (int i = 0; i < tokens.length; i++) {
            System.out.printf("  %s: %.4f%n", tokens[i], (double) tokenCounts[i] / trials);
        }
        check(Math.abs((double) tokenCounts[1] / trials - 0.6) < 0.01, true);
    }

    static void check(Object actual, Object expected) {
        boolean ok = Objects.equals(actual, expected);
        System.out.printf("%s  expected=%s  actual=%s%n", ok ? "PASS" : "FAIL", expected, actual);
    }
}
