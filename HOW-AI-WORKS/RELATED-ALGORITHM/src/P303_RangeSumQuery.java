import java.util.*;

/**
 * 303. Range Sum Query - Immutable · Easy
 * https://leetcode.com/problems/range-sum-query-immutable/
 *
 * [문제]
 *   정수 배열 nums가 주어진다. sumRange(left, right)를 여러 번 호출할 때마다
 *   nums[left] + ... + nums[right] (양 끝 포함)를 반환한다. 배열은 바뀌지 않는다.
 *
 * [풀이] 누적합 (prefix sum)
 *   prefix[i] = nums[0] + ... + nums[i-1] (앞의 i개 합)을 생성자에서 한 번만 만들어 둔다.
 *   - prefix 길이를 n + 1로 두고 prefix[0] = 0으로 시작하면 left = 0일 때도 예외 처리가 필요 없다.
 *   - sumRange(left, right) = prefix[right + 1] - prefix[left]
 *       예) nums = [-2, 0, 3, -5, 2, -1]
 *           prefix = [0, -2, -2, 1, -4, -2, -3]
 *           sumRange(2, 5) = prefix[6] - prefix[2] = -3 - (-2) = -1
 *   - 생성 O(n), 질의 O(1), 공간 O(n)
 *   - 매번 반복문으로 더하면 질의마다 O(n)이다. 질의가 최대 10⁴번이라 미리 만들어 두는 편이 낫다.
 *
 * [AI 연결]
 *   1) 인과 마스크 (mini-gpt/model.py의 CausalSelfAttention)
 *      - prefix[i]는 "앞에서부터 i번째까지 쌓인 정보"만 사용한다. 뒤의 값은 절대 쓰지 않는다.
 *      - 인과 마스크를 씌운 어텐션도 i번째 토큰은 0~i번째 토큰만 섞는다.
 *        모든 가중치가 같다면 i번째 출력 = prefix[i + 1] / (i + 1), 즉 누적 평균이 된다.
 *   2) 528. Random Pick with Weight의 준비 단계 (torch.multinomial)
 *      - 가중치의 누적합을 만들어 두면 [prefix[i], prefix[i + 1]) 구간의 길이가 곧 nums[i]다.
 *        0 ~ 합계 사이 난수가 어느 구간에 떨어지는지 이진 탐색으로 찾는 것이 가중치 샘플링이다.
 */
public class P303_RangeSumQuery {

    // ===== LeetCode 제출 영역 =====
    static class NumArray {

        private final int[] prefix;

        public NumArray(int[] nums) {
            prefix = new int[nums.length + 1];
            for (int i = 0; i < nums.length; i++) {
                prefix[i + 1] = prefix[i] + nums[i];
            }
        }

        public int sumRange(int left, int right) {
            return prefix[right + 1] - prefix[left];
        }
    }
    // ===========================

    public static void main(String[] args) {
        // LeetCode 예제
        NumArray a = new NumArray(new int[]{-2, 0, 3, -5, 2, -1});
        check(a.sumRange(0, 2), 1);
        check(a.sumRange(2, 5), -1);
        check(a.sumRange(0, 5), -3);

        // 원소 하나 (left == right)
        check(a.sumRange(3, 3), -5);

        // 길이 1 배열
        NumArray b = new NumArray(new int[]{7});
        check(b.sumRange(0, 0), 7);

        // 인과 마스크 관점: 가중치가 모두 같으면 i번째 출력 = 0~i 누적 평균
        int[] nums = {2, 4, 6, 8};
        NumArray c = new NumArray(nums);
        double[] expectedAvg = {2.0, 3.0, 4.0, 5.0};
        for (int i = 0; i < nums.length; i++) {
            check((double) c.sumRange(0, i) / (i + 1), expectedAvg[i]);
        }
    }

    static void check(Object actual, Object expected) {
        boolean ok = Objects.equals(actual, expected);
        System.out.printf("%s  expected=%s  actual=%s%n", ok ? "PASS" : "FAIL", expected, actual);
    }
}
