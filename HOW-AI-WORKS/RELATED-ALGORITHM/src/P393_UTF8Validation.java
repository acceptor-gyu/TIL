import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 393. UTF-8 Validation · Medium
 * https://leetcode.com/problems/utf-8-validation/
 *
 * [문제]
 *   정수 배열 data의 각 원소를 1바이트(하위 8비트)로 보고, 이 바이트 열이 올바른 UTF-8인지 판별한다.
 *   UTF-8 문자는 1 ~ 4바이트이고, 첫 바이트의 앞쪽 비트가 문자의 바이트 수를 알려 준다.
 *
 *     | 바이트 수 | 첫 바이트  | 이어지는 바이트   |
 *     | 1         | 0xxxxxxx   | 없음              |
 *     | 2         | 110xxxxx   | 10xxxxxx × 1      |
 *     | 3         | 1110xxxx   | 10xxxxxx × 2      |
 *     | 4         | 11110xxx   | 10xxxxxx × 3      |
 *
 * [풀이] 상태 하나(remain)로 한 번 훑기
 *   remain = "지금 문자에서 앞으로 더 와야 하는 이어지는 바이트(10xxxxxx) 수"
 *   1) remain == 0 : 지금 바이트는 새 문자의 첫 바이트다. 앞쪽 비트를 보고 remain을 정한다.
 *        - 10xxxxxx(이어지는 바이트가 첫 자리에 옴), 11111xxx(5바이트 이상)는 false
 *   2) remain > 0  : 지금 바이트는 반드시 10xxxxxx여야 한다. 맞으면 remain--, 아니면 false
 *   3) 끝까지 읽은 뒤 remain == 0이어야 한다. 0이 아니면 마지막 문자가 중간에 잘린 것이다.
 *   - 시간 O(n), 공간 O(1)
 *
 *   앞쪽 k비트만 남기려면 8 - k칸을 오른쪽으로 민다. 뒤쪽 x 비트는 오른쪽 끝 밖으로 사라진다.
 *     | 확인할 패턴 | 남길 앞 비트 수 | 시프트 |
 *     | 0           | 1               | >> 7   |
 *     | 10          | 2               | >> 6   |
 *     | 110         | 3               | >> 5   |
 *     | 1110        | 4               | >> 4   |
 *     | 11110       | 5               | >> 3   |
 *
 *     [235, 140, 140] = [11101011, 10001100, 10001100]
 *     | 바이트   | 판단                     | remain |
 *     | 11101011 | 1110 → 3바이트 문자 시작 | 2      |
 *     | 10001100 | 10 → 이어지는 바이트     | 1      |
 *     | 10001100 | 10 → 이어지는 바이트     | 0      | → 끝에서 remain == 0, true
 *
 * [처음 풀이에서 틀렸던 부분]
 *   - (d >> 0) == 0 으로 1바이트 문자를 검사했다.
 *       >> 0은 한 칸도 밀지 않으므로 d == 0일 때만 참이 된다. 'A'(65) 같은 ASCII를 놓친다. → >> 7
 *   - 1바이트 분기에만 continue가 빠졌다.
 *       if + continue 구조에서 하나라도 빠지면 아래 조건으로 흘러가 맨 끝 return false에 걸린다.
 *       ([65], [0] 모두 false가 나왔다.) else if 체인이면 이런 실수가 생기지 않는다.
 *   - 3바이트 문자(1110xxxx)에서 remain = 1로 적었다. (→ 2)
 *       세 번째 바이트를 새 문자의 첫 바이트로 착각해서 [235, 140, 140]이 false가 된다.
 *   - 주석은 맞게 썼는데 값이 달랐다. 분기를 복사해서 고칠 때 주석과 값을 같이 확인할 것.
 *
 * [다른 풀이] 비트 패턴은 숫자 구간과 같다.
 *   0xxxxxxx = 0 ~ 127, 10xxxxxx = 128 ~ 191, 110xxxxx = 192 ~ 223,
 *   1110xxxx = 224 ~ 239, 11110xxx = 240 ~ 247, 11111xxx = 248 ~ 255
 *   그래서 (d >> 5) == 0b110 은 192 <= d && d <= 223 과 같다. 비트 연산 없이 범위 비교로도 풀 수 있다.
 *
 * [AI 연결]
 *   BGE-M3.md (ch30 code/bpe.py)의 바이트 단위 BPE
 *   - 학습과 인코딩은 list(text.encode("utf-8"))로 시작한다. 토큰의 재료가 바로 이 문제의 바이트다.
 *     영어 한 글자는 1바이트, 한글 한 글자는 3바이트라서 영어로만 학습한 토크나이저는 한글을 거의 압축하지 못한다.
 *   - 토큰 경계가 문자 중간에 걸리면 바이트 열이 이 검사를 통과하지 못한다.
 *     그래서 decode에 errors="replace"가 필요하고, 스트리밍 출력은 문자가 완성될 때까지 바이트를 모아 둔다.
 *   - 이어지는 바이트가 항상 10으로 시작하고 첫 바이트는 절대 10으로 시작하지 않는 자기 동기화 설계 덕분에,
 *     상태 하나만으로 한 번에 검증할 수 있다.
 *     (Network/261211_01_UTF-8은_바이트_열_중간에서도_문자_경계를_찾을_수_있다.md)
 */
public class P393_UTF8Validation {

    // ===== LeetCode 제출 영역 =====
    static class Solution {
        public boolean validUtf8(int[] data) {
            // 정수 배열 data
            // UTF-8 인코딩이 유효한지 응답

            int remain = 0; // 남은 바이트 수

            for (int d : data) {
                // d & 0xFF => 0xFF는 하위 8비트가 모두 1
                // &(AND 연산자)는 두 비트가 모두 1일 때만 1이 되므로, 하위 8비트는 그대로 남고 그 위 비트는 모두 0이 된다
                // 문제에서 하위 8비트만 보기 때문에 선처리
                d &= 0xFF;

                if (remain == 0) {

                    // d >> 7 => 오른쪽으로 7칸 밀면 8비트 중 맨 앞의 1비트만 남음
                    // 맨 앞 비트가 0이면 패턴이 0xxxxxxx이므로 1바이트 문자(ASCII)
                    // 이어지는 바이트가 불필요하므로 remain은 0으로 둔다
                    if ((d >> 7) == 0b0) {
                        remain = 0;
                        continue;
                    }

                    // d >> 5 => 오른쪽으로 5칸 밀면 8비트 중 맨 앞의 3비트만 남음
                    // 앞의 3비트가 110이면 패턴이 110xxxxx이므로 2바이트 문자의 첫 바이트
                    // 뒤에 이어지는 바이트가 1개 더 와야 한다.
                    if ((d >> 5) == 0b110) {
                        remain = 1;
                        continue;
                    }

                    // d >> 4 => 오른쪽으로 4칸 밀면 앞의 4비트만 남음
                    // 앞의 4비트가 1110이면 패턴이 1110xxxx이므로 3바이트 문자
                    // 뒤에 이어지는 바이트가 2개 더 와야 한다.
                    if ((d >> 4) == 0b1110) {
                        remain = 2;
                        continue;
                    }

                    // d >> 3 => 오른쪽으로 3칸 밀면 앞의 5비트만 남음
                    // 앞의 5비트가 11110이면 패턴이 11110xxx이므로 4바이트 문자의 첫 바이트
                    // 뒤에 이어지는 바이트가 3개 더 와야 한다.
                    if ((d >> 3) == 0b11110) {
                        remain = 3;
                        continue;
                    }

                    // 위 네 가지에 모두 해당되지 않는 경우
                    // 1. 10xxxxxx -> 뒤에 이어지는 바이트인데 첫 바이트 자리에 옴
                    // 2. 11111xxx -> UTF-8에는 5바이트 이상인 문자가 없음
                    // 둘 다 잘못된 UTF-8 형식에 유효하지 않은 형태이므로 false
                    return false;

                // remain > 0이면 뒤에 이어지는 바이트
                } else {
                    // d >> 6 => 오른쪽으로 6칸 밀면 앞의 2비트만 남는다
                    // 앞 2비트가 10이 아니면 이어지는 바이트(10xxxxxx)가 아님
                    // 뒤에 이어지는 바이트 형태가 아니므로 false
                    if ((d >> 6) != 0b10) {
                        return false;
                    }

                    // 이어지는 바이트 하나 확인 후 남은 개수 1 감소
                    // 0이 되면 문자 하나가 완성
                    remain--;
                }
            }
            return remain == 0;
        }
    }
    // ===========================

    public static void main(String[] args) {
        // 1) LeetCode 예제 1: 2바이트 문자 + 1바이트 문자
        run(new int[]{197, 130, 1}, true);

        // 2) LeetCode 예제 2: 3바이트 문자인데 세 번째 바이트가 10xxxxxx가 아님
        run(new int[]{235, 140, 4}, false);

        // 3) 처음 풀이에서 틀렸던 경우: ASCII (>> 0, continue 누락)
        run(new int[]{65}, true);
        run(new int[]{0}, true);

        // 4) 처음 풀이에서 틀렸던 경우: 올바른 3바이트 문자 (remain = 1로 적었을 때 false)
        run(new int[]{235, 140, 140}, true);

        // 5) 4바이트 문자: 😀 = F0 9F 98 80
        run(new int[]{0xF0, 0x9F, 0x98, 0x80}, true);

        // 6) 이어지는 바이트(10xxxxxx)가 첫 바이트 자리에 옴
        run(new int[]{0b10000000}, false);

        // 7) 11111xxx: 5바이트 이상인 문자는 없음
        run(new int[]{0b11111000, 0b10000000, 0b10000000, 0b10000000, 0b10000000}, false);

        // 8) 마지막 문자가 잘림: 3바이트 문자인데 2바이트만 있음 (끝의 remain == 0 검사)
        run(new int[]{0b11100000, 0b10000000}, false);

        // 9) 하위 8비트만 본다: 453 = 1_11000101 → 197 (d &= 0xFF)
        run(new int[]{453, 130}, true);

        // 10) AI 연결: 바이트 단위 BPE의 재료
        //     Java byte는 -128 ~ 127이라 0xEC 같은 값이 음수(-20)로 들어오지만, d &= 0xFF가 0 ~ 255로 되돌린다.
        byte[] hello = "hi 안녕".getBytes(StandardCharsets.UTF_8);
        check(hello.length, 9); // h, i, 공백은 1바이트씩, 안, 녕은 3바이트씩 → 3 + 6
        run(toInts(hello), true);

        //     토큰 경계가 "안"의 중간(앞 2바이트)에서 끊기면 깨진 UTF-8이 된다.
        //     bpe.py의 decode에 errors="replace"가 필요한 이유
        run(toInts(Arrays.copyOf(hello, 5)), false);
    }

    static void run(int[] data, boolean expected) {
        check(new Solution().validUtf8(data), expected);
    }

    static int[] toInts(byte[] bytes) {
        int[] out = new int[bytes.length];
        for (int i = 0; i < bytes.length; i++) out[i] = bytes[i]; // 부호 있는 값 그대로 넘긴다
        return out;
    }

    static void check(Object actual, Object expected) {
        boolean ok = Objects.equals(actual, expected);
        System.out.printf("%s  expected=%s  actual=%s%n", ok ? "PASS" : "FAIL", expected, actual);
    }
}
