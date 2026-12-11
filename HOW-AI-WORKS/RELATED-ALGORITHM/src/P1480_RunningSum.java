import java.util.*;

/**
 * 1480. Running Sum of 1d Array · Easy
 * https://leetcode.com/problems/running-sum-of-1d-array/
 *
 * [문제]
 *   정수 배열 nums의 누적합 배열을 반환한다.
 *     runningSum[i] = nums[0] + nums[1] + ... + nums[i]
 *     예) [1, 2, 3, 4] → [1, 3, 6, 10]
 *   - 1 <= nums.length <= 1000 이므로 빈 배열은 들어오지 않는다. (answer[0] = nums[0]이 안전한 이유)
 *
 * [풀이] 바로 앞 결과를 재사용하기
 *   answer[i] = answer[i - 1] + nums[i]
 *   - answer[i - 1]에 이미 nums[0] ~ nums[i - 1]의 합이 들어 있으므로, nums[i] 하나만 더하면 된다.
 *   - i마다 0부터 다시 더하면 O(n²)이지만, 앞 결과를 재사용하면 O(n)이다.
 *   - 시간 O(n), 공간 O(n) (반환 배열)
 *
 *     nums = [3, 1, 2, 10, 1]
 *     | i | nums[i] | answer[i - 1] | answer[i]     |
 *     | 0 | 3       | -             | 3 (시작값)    |
 *     | 1 | 1       | 3             | 4             |
 *     | 2 | 2       | 4             | 6             |
 *     | 3 | 10      | 6             | 16            |
 *     | 4 | 1       | 16            | 17            | → [3, 4, 6, 16, 17]
 *
 * [다른 풀이] 제자리(in-place)
 *   for (i = 1; i < n; i++) nums[i] += nums[i - 1];
 *   - 새 배열 없이 입력 배열에 덮어쓴다. 추가 공간 O(1)
 *   - nums[i - 1]은 이미 누적합으로 바뀐 값이지만, 그게 바로 필요한 값이라 덮어써도 안전하다.
 *   - 대신 입력 배열이 바뀌므로, 호출한 쪽이 원래 값을 다시 써야 한다면 쓸 수 없다.
 *
 * [303. Range Sum Query와의 차이]
 *   1480은 answer[i] = 앞 i + 1개의 합 (길이 n)
 *   303은 prefix[i] = 앞 i개의 합 (길이 n + 1, prefix[0] = 0)
 *   303은 구간 합 prefix[right + 1] - prefix[left]를 left = 0에서도 예외 없이 쓰려고 한 칸을 앞에 둔다.
 *
 * [AI 연결]
 *   mini-gpt/model.py의 CausalSelfAttention (인과 마스크)
 *   - answer[i]는 0 ~ i번째 값만 사용한다. i보다 뒤의 값은 절대 쓰지 않는다.
 *     인과 마스크를 씌운 어텐션도 i번째 토큰은 0 ~ i번째 토큰만 섞는다. (미래 토큰을 보지 않는다)
 *   - 누적합은 하삼각 행렬 곱과 같다.
 *       torch.tril(ones(T, T)) @ x
 *       [1 0 0 0]   [x0]   [x0            ]
 *       [1 1 0 0] @ [x1] = [x0 + x1       ]
 *       [1 1 1 0]   [x2]   [x0 + x1 + x2  ]
 *       [1 1 1 1]   [x3]   [x0 + ... + x3 ]
 *     어텐션은 이 1 자리에 softmax로 구한 가중치를 넣은 것이다.
 *     가중치가 모두 같으면 각 행이 1 / (i + 1)이 되어 i번째 출력 = 누적 평균이 된다.
 *   - 뒤쪽 값을 바꿔도 앞쪽 결과는 그대로다. 그래서 학습 때 한 문장의 모든 위치를 한 번에 계산해도
 *     각 위치가 "앞만 보고 다음 토큰을 맞히는" 문제가 된다.
 */
public class P1480_RunningSum {

    // ===== LeetCode 제출 영역 =====
    static class Solution {
        public int[] runningSum(int[] nums) {

            int[] answer = new int[nums.length];
            answer[0] = nums[0]; // 첫 칸은 앞에 더할 값이 없으므로 자기 자신

            for (int i = 1; i < nums.length; i++) {
                // answer[i - 1]에 nums[0] ~ nums[i - 1]의 합이 이미 있으니 nums[i]만 더한다.
                answer[i] = answer[i - 1] + nums[i];
            }

            return answer;
        }
    }
    // ===========================

    public static void main(String[] args) {
        // 1) LeetCode 예제
        run(new int[]{1, 2, 3, 4}, new int[]{1, 3, 6, 10});
        run(new int[]{1, 1, 1, 1, 1}, new int[]{1, 2, 3, 4, 5});
        run(new int[]{3, 1, 2, 10, 1}, new int[]{3, 4, 6, 16, 17});

        // 2) 길이 1: 반복문을 한 번도 돌지 않는다.
        run(new int[]{7}, new int[]{7});

        // 3) 음수 포함 (303 예제와 같은 배열)
        run(new int[]{-2, 0, 3, -5, 2, -1}, new int[]{-2, -2, 1, -4, -2, -3});

        // 4) 제자리 풀이도 같은 결과
        int[] inPlace = {3, 1, 2, 10, 1};
        for (int i = 1; i < inPlace.length; i++) inPlace[i] += inPlace[i - 1];
        check(Arrays.toString(inPlace), "[3, 4, 6, 16, 17]");

        // 5) AI 연결: 하삼각 행렬(tril) 곱 = 누적합
        int[] x = {2, 4, 6, 8};
        check(Arrays.toString(trilMatmul(x)), Arrays.toString(new Solution().runningSum(x)));

        // 6) AI 연결: 가중치가 모두 같은 인과 어텐션 = 누적 평균
        int[] sum = new Solution().runningSum(x);
        double[] avg = new double[x.length];
        for (int i = 0; i < x.length; i++) avg[i] = (double) sum[i] / (i + 1);
        check(Arrays.toString(avg), "[2.0, 3.0, 4.0, 5.0]");

        // 7) AI 연결: 뒤쪽(미래) 값을 바꿔도 앞쪽 결과는 그대로다.
        int[] before = new Solution().runningSum(new int[]{2, 4, 6, 8});
        int[] after = new Solution().runningSum(new int[]{2, 4, 6, 100});
        check(Arrays.toString(Arrays.copyOf(after, 3)), Arrays.toString(Arrays.copyOf(before, 3)));
    }

    // torch.tril(torch.ones(T, T)) @ x 를 직접 계산한다. j <= i 인 칸만 1이다.
    static int[] trilMatmul(int[] x) {
        int n = x.length;
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                int mask = (j <= i) ? 1 : 0;
                out[i] += mask * x[j];
            }
        }
        return out;
    }

    static void run(int[] nums, int[] expected) {
        check(Arrays.toString(new Solution().runningSum(nums)), Arrays.toString(expected));
    }

    static void check(Object actual, Object expected) {
        boolean ok = Objects.equals(actual, expected);
        System.out.printf("%s  expected=%s  actual=%s%n", ok ? "PASS" : "FAIL", expected, actual);
    }
}
