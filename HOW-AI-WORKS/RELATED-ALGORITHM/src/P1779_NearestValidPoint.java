import java.util.*;

/**
 * 1779. Find Nearest Point That Has the Same X or Y Coordinate · Easy
 * https://leetcode.com/problems/find-nearest-point-that-has-the-same-x-or-y-coordinate/
 *
 * [문제]
 *   내 위치 (x, y)와 점 목록 points가 주어진다.
 *   x 또는 y 좌표가 나와 같은 점(유효한 점) 중 맨해튼 거리가 가장 가까운 점의 인덱스를 반환한다.
 *   거리가 같으면 인덱스가 가장 작은 점, 유효한 점이 없으면 -1.
 *
 * [풀이]
 *   전체를 한 번 훑으면서 유효한 점만 거리를 계산하고, 지금까지의 최솟값보다 "작을 때만" 갱신한다.
 *   - `>` (엄격 비교)로 갱신하기 때문에 동점이면 먼저 나온(작은) 인덱스가 유지된다.
 *   - 시간 O(n), 공간 O(1)
 *
 * [AI 연결] 02-DISTANCE-METRIC.md
 *   - 맨해튼 거리(L1) = |dx| + |dy|, 유클리드 거리(L2) = sqrt(dx² + dy²)
 *   - 이 문제의 유효한 점은 x나 y 중 하나가 같아서 dx 또는 dy가 0이다.
 *     → 축 하나로만 떨어져 있으므로 L1 == L2. 어떤 거리를 써도 답이 같다.
 *   - 임베딩 검색도 "기준(질의)과의 거리를 전부 계산 → 최솟값 선택"이라는 구조가 같다.
 *     차이는 2차원 대신 수백~수천 차원, L1 대신 코사인 유사도를 쓴다는 점.
 */
public class P1779_NearestValidPoint {

    // ===== LeetCode 제출 영역 =====
    static class Solution {
        public int nearestValidPoint(int x, int y, int[][] points) {

            int manhattanDistance = Integer.MAX_VALUE;
            int answer = -1;

            for (int i = 0; i < points.length; i++) {
                if (x == points[i][0] || y == points[i][1]) {
                    if (manhattanDistance > (Math.abs(points[i][0] - x) + Math.abs(points[i][1] - y))) {
                        manhattanDistance = Math.abs(points[i][0] - x) + Math.abs(points[i][1] - y);
                        answer = i;
                    }
                }
            }
            return answer;
        }
    }
    // ===========================

    public static void main(String[] args) {
        Solution s = new Solution();

        // LeetCode 예제
        check(s.nearestValidPoint(3, 4, new int[][]{{1, 2}, {3, 1}, {2, 4}, {2, 3}, {4, 4}}), 2);
        check(s.nearestValidPoint(3, 4, new int[][]{{3, 4}}), 0);
        check(s.nearestValidPoint(3, 4, new int[][]{{2, 3}}), -1);

        // 동점이면 작은 인덱스: (2,4)와 (4,4) 모두 거리 1 → 0
        check(s.nearestValidPoint(3, 4, new int[][]{{2, 4}, {4, 4}}), 0);
    }

    static void check(Object actual, Object expected) {
        boolean ok = Objects.equals(actual, expected);
        System.out.printf("%s  expected=%s  actual=%s%n", ok ? "PASS" : "FAIL", expected, actual);
    }
}
