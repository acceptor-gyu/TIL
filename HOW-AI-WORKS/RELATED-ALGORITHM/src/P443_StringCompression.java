import java.util.*;

/**
 * 443. String Compression · Medium
 * https://leetcode.com/problems/string-compression/
 *
 * [문제]
 *   문자 배열 chars에서 같은 문자가 연속된 덩어리(그룹)를 "문자 + 개수"로 압축한다.
 *     예) ['a','a','b','b','c','c','c'] → "a2b2c3"
 *   - 그룹 길이가 1이면 문자만 쓴다. 개수 1은 생략한다.        "abc"   → "abc"
 *   - 같은 문자라도 떨어져 있으면 다른 그룹이다.               "aabaa" → "a2ba2"
 *   - 개수가 10 이상이면 자릿수마다 한 칸씩 쓴다.              b × 12  → 'b','1','2'
 *   결과는 새 문자열이 아니라 입력 배열 chars의 앞쪽에 덮어쓰고(추가 공간 O(1)),
 *   압축 결과의 "길이"를 반환한다. 채점기는 그 길이만큼만 읽고 뒤쪽 값은 무시한다.
 *
 * [풀이] 투 포인터 (읽는 위치 reader, 쓰는 위치 writer)
 *   1) reader로 같은 문자가 끝나는 곳까지 이동해 그룹 길이 count = reader - start를 센다.
 *   2) writer 위치에 문자를 쓴다.
 *   3) count > 1이면 Integer.toString(count)를 한 글자씩 쓴다. (12 → '1', '2')
 *        - count > 1   : 개수를 "쓸지 말지" (1만 생략, 2 ~ 9도 써야 한다)
 *        - 자릿수 나누기 : toString이 처리하므로 count >= 10을 따로 나눌 필요가 없다.
 *   - 덮어써도 되는 이유: 그룹 하나에서 쓰는 칸 수가 읽은 칸 수보다 많지 않다.
 *       1개 → 1칸(a), 2개 → 2칸(a2), 12개 → 3칸(b12)
 *     그래서 writer는 reader를 앞지르지 않고, 아직 읽지 않은 값을 덮어쓰지 않는다.
 *   - 안쪽 while로 그룹 끝까지 가므로 마지막 그룹도 따로 처리할 필요가 없다.
 *     (chars[i] != chars[i + 1]로 비교하는 for문은 마지막 그룹을 빠뜨리기 쉽다.)
 *   - 시간 O(n), 공간 O(1) (길이 ≤ 2000이라 개수 문자열은 최대 4글자)
 *
 *     ['a','a','b','c','c','c']
 *     | 그룹 | 쓰는 값   | 배열 상태          | writer |
 *     | aa   | a, 2      | [a,2,b,c,c,c]      | 2      |
 *     | b    | b         | [a,2,b,c,c,c]      | 3      |
 *     | ccc  | c, 3      | [a,2,b,c,3,c]      | 5      | → 반환 5, 유효 부분 "a2bc3"
 *
 * [AI 연결]
 *   BGE-M3.md (ch30 code/bpe.py)의 merge(ids, pair, idx)
 *   - 배열을 앞에서부터 한 번 훑으며 패턴이 맞으면 압축해서 쓰고, 읽는 포인터를 여러 칸 건너뛴다.
 *     443은 같은 문자의 연속을 "문자 + 개수"로, merge는 특정 토큰 쌍을 새 토큰 번호 하나로 바꾼다.
 *   - merge는 새 리스트 out에 쓰고 443은 제자리에 쓰지만,
 *     "읽는 위치와 쓰는 위치를 분리한다"는 생각은 같다.
 */
public class P443_StringCompression {

    // ===== LeetCode 제출 영역 =====
    static class Solution {
        public int compress(char[] chars) {

            int reader = 0;
            int writer = 0;
            char now;

            while (reader < chars.length) {

                now = chars[reader];
                int start = reader;

                // 같은 문자가 끝나는 곳까지 reader를 옮긴다.
                while (reader < chars.length && chars[reader] == now) {
                    reader++;
                }

                int count = reader - start; // 현재 문자와 동일한 문자 개수

                chars[writer] = now;
                writer++;

                // 개수 1은 생략, 2 이상이면 자릿수마다 한 칸씩 (12 → '1', '2')
                if (count > 1) {
                    for (char digit : Integer.toString(count).toCharArray()) {
                        chars[writer] = digit;
                        writer++;
                    }
                }
            }
            return writer;
        }
    }
    // ===========================

    public static void main(String[] args) {
        // 1) LeetCode 예제 1: 기본
        run("aabbccc", "a2b2c3");

        // 2) LeetCode 예제 2: 문자 하나
        run("a", "a");

        // 3) LeetCode 예제 3: 개수 12 → '1', '2' 두 칸
        run("a" + "b".repeat(12), "ab12");

        // 4) 개수 1은 생략 (조건이 count >= 10이었다면 2 ~ 9도 빠져서 "abc"가 된다)
        run("abc", "abc");
        run("aab", "a2b");

        // 5) 같은 문자라도 떨어져 있으면 다른 그룹
        run("aabaa", "a2ba2");

        // 6) 자릿수 경계: 9 → 1칸, 10 → 2칸, 100 → 3칸
        run("a".repeat(9), "a9");
        run("a".repeat(10), "a10");
        run("a".repeat(100), "a100");

        // 7) 마지막 그룹도 빠짐없이 처리되는지
        run("abbb", "ab3");

        // 8) 문자, 숫자, 기호도 같은 규칙 (숫자 문자도 그냥 한 종류의 문자다)
        run("11#", "12#");

        // 9) AI 연결: BPE merge. 쌍 (1, 2)를 새 토큰 99로 압축한다.
        //    읽는 위치 i는 2칸 건너뛰고, 쓰는 쪽(out)은 1칸만 늘어난다.
        int[] ids = {1, 2, 3, 1, 2, 2};
        check(Arrays.toString(merge(ids, 1, 2, 99)), "[99, 3, 99, 2]");
    }

    // 압축 후 반환 길이만큼만 잘라서 기대값과 비교한다. (채점기와 같은 방식)
    static void run(String input, String expected) {
        char[] chars = input.toCharArray();
        int len = new Solution().compress(chars);
        check(new String(chars, 0, len), expected);
        check(len, expected.length());
    }

    // bpe.py의 merge를 Java로 옮긴 것: ids에서 (a, b) 쌍을 idx로 바꾼다.
    static int[] merge(int[] ids, int a, int b, int idx) {
        int[] out = new int[ids.length];
        int write = 0;
        int i = 0;
        while (i < ids.length) {
            if (i < ids.length - 1 && ids[i] == a && ids[i + 1] == b) {
                out[write++] = idx;
                i += 2;
            } else {
                out[write++] = ids[i];
                i += 1;
            }
        }
        return Arrays.copyOf(out, write);
    }

    static void check(Object actual, Object expected) {
        boolean ok = Objects.equals(actual, expected);
        System.out.printf("%s  expected=%s  actual=%s%n", ok ? "PASS" : "FAIL", expected, actual);
    }
}
