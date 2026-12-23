# prod 크기를 추측이 아니라 dev 측정값으로 정했다 — 무엇을 잃으면 영구적인가로 나눈 비용

prod 설정 파일은 아무것도 돌기 전에 쓰였다. 태스크는 1 vCPU에 3 GiB, DB는 Multi-AZ, Redis에는 복제본까지 붙어 있었다. 틀린 값은 아니었지만 **근거가 없는 값**이었다. "운영이니까 넉넉하게"는 설명이 아니라 기분이다.

dev가 Fargate에서 며칠 돌고 지표가 쌓인 뒤에 prod를 다시 썼다. 원칙은 둘이다. **크기는 측정값으로 정하고, 이중화는 "잃으면 영구적인가"로 정한다.** 그러자 prod는 처음 계획보다 작아졌는데, 가용성은 오히려 나아졌다.

> 사내 저장소 기준이라 프로젝트명·도메인 같은 식별자는 일반화해서 적는다.

---

## 1. 처음 prod는 무엇을 근거로 했나

Terragrunt로 dev와 prod가 같은 루트 모듈을 부르고, 환경 파일에서 크기만 다르게 준다. 바꾸기 전 prod는 이랬다.

| 항목 | dev | prod (변경 전) |
| --- | --- | --- |
| API 태스크 CPU / 메모리 | 512 / 2048 | **1024 / 3072** |
| API 애플리케이션 컨테이너 | 1536 MiB | **2560 MiB** |
| 게이트웨이 태스크 CPU | 256 | **512** |
| API·게이트웨이 태스크 수 | 1~2 | 2~4 |
| RDS | `db.t4g.micro`, 단일 AZ | **`db.t4g.small`, Multi-AZ** |
| ElastiCache | `cache.t4g.micro`, 복제본 0 | **`cache.t4g.small`, 복제본 1** |

prod 쪽 값은 "dev보다 한 단계 위"라는 것 말고는 이유가 적혀 있지 않았다. 게이트웨이 CPU에만 주석이 있었다.

```hcl
dev 와 달리 CPU 를 0.5 vCPU 로 둔다. 
스케일 아웃이 늦는 것이 곧 사용자가 기다리는 것이므로, 기동 시간을 grace period 로 견디기보다 짧게 만드는 편이 낫다.
realtime_task_cpu = 512
```

이것도 측정이 아니라 예상이다. 실제로 기동이 얼마나 걸리는지, 그게 사용자에게 보이는지는 아직 아무도 본 적이 없었다.

---

## 2. dev가 보여 준 숫자

Fargate로 옮기고 Datadog AWS 통합을 붙이고 나서야 컨테이너 단위 지표가 보였다. (그 과정에서 드러난 관측 구멍은 [모니터는 OK였는데 아무것도 보고 있지 않았다](./모니터는_OK였는데_아무것도_보고_있지_않았다.md)에, 이전 자체는 [호스트를 가지지 않으니 없어진 일들](./호스트를_가지지_않으니_없어진_일들_EC2에서_Fargate로.md)에 따로 적었다.)

| 지표 | 측정값 | 한도 | 비율 |
| --- | --- | --- | --- |
| API 컨테이너 메모리 최대 | 550 MiB | 1536 MiB | 36% |
| 힙 사용 | 149 MiB | 742 MiB | 20% |
| CPU 평균 | 3.5% | 0.5 vCPU | — |

힙 상한 742 MiB는 이미지에 박힌 설정에서 나온다.

```dockerfile
ENV JAVA_OPTS="-XX:MaxRAMPercentage=50.0"
```

컨테이너 한도 1536 MiB의 절반이다. 나머지 절반은 메타스페이스·스레드 스택·코드 캐시·APM 에이전트 같은 힙 밖 메모리 몫이다. Fargate에는 swap이 없어서, EC2 시절처럼 순간 초과를 swap이 받아 주지 않는다. 그 초과는 곧바로 태스크 종료가 된다. 힙을 절반으로 묶은 이유가 그것이다.

결론은 단순했다. **dev 크기에서도 남는다.** 그 위에 1 vCPU를 줄 이유는 없었다.

---

## 3. 큰 태스크 하나보다 작은 태스크 둘

prod는 dev와 **같은 크기**를 쓰고, 대신 **두 대**로 시작한다.

```hcl
# dev 와 같은 크기를 쓴다. 큰 태스크를 적게 두는 것보다 같은 값으로 작은 태스크를 여러
# 대 두는 편이 낫다 — 한 대가 죽어도 나머지가 받고, 가용영역도 나뉜다.
application_task_cpu         = 512
application_task_memory      = 2048
application_container_memory = 1536

application_desired_count = 2
application_min_capacity  = 2
application_max_capacity  = 4
```

같은 돈이라면 작은 태스크 여럿이 낫다.

| | 큰 태스크 1대 | 작은 태스크 2대 |
| --- | --- | --- |
| 한 대가 죽으면 | 서비스 중단 | 나머지가 받는다 |
| 가용 영역 장애 | 함께 죽는다 | 두 AZ에 나뉜다 |
| 배포 중 | 교체 태스크 하나에 의존 | 한 대씩 교체 |
| 남는 용량 | 한 덩어리로 놀고 있다 | 오토스케일링 단위가 작다 |

게이트웨이 CPU도 512에서 dev와 같은 256으로 내렸다. 게이트웨이는 연결을 붙들 뿐 계산하지 않는다. 오토스케일링 기준도 그 성격에 맞춰 API(70%)보다 낮은 60%다. CPU가 의미 있게 오를 때쯤이면 이미 연결을 아주 많이 들고 있다는 뜻이기 때문이다.

### 사이드카까지 더해도 태스크 안에 들어가는가

Fargate 태스크에는 애플리케이션 말고도 Datadog 에이전트(320 MiB)와 로그 라우터(128 MiB) 사이드카가 붙는다. 모든 컨테이너에 하드 한도를 걸었으므로, **한도의 합이 태스크 메모리 안이면 어떤 컨테이너도 태스크를 넘길 수 없다.**

| 태스크 | 앱 + 에이전트 + 로그 라우터 | 태스크 메모리 |
| --- | --- | --- |
| API | 1536 + 320 + 128 = 1984 | 2048 |
| 게이트웨이 | 768 + 320 + 128 = 1216 | 2048 |

게이트웨이가 2 GiB인 것은 게이트웨이가 무거워서가 아니다. 사이드카를 더하면 1 GiB 티어를 넘기 때문이다.

---

## 4. Multi-AZ와 Redis 복제본을 뺀 이유

비용표에서 가장 비싼 두 줄이 Multi-AZ RDS와 Redis 복제본이었다. 둘 다 "이중화"라는 같은 이름으로 묶이지만 **지키는 대상이 다르다.**

| | 잃으면 | 복구 방법 | 나중에 켜는 비용 |
| --- | --- | --- | --- |
| RDS | **영구 손실** | PITR로 새 인스턴스 복원 | Multi-AZ 전환은 제자리 변경, 다운타임 없음 |
| Redis | 실시간 티켓·리프레시 토큰 | 다시 로그인·재연결 | — |

### Redis는 잃어도 되는 것만 들고 있다

Redis에 있는 것은 실시간 연결 티켓, 접속 상태, 리프레시 토큰이다. 노드가 통째로 사라지면 사용자는 로그아웃되고 SSE가 끊긴다. 불편하지만 **다시 로그인하면 원래대로 돌아온다.** 복구할 수 없는 상태는 하나도 없다. 그래서 복제본 0, 노드도 micro다.

```hcl
# 레플리카는 두지 않는다. Redis 가 들고 있는 것은 실시간 티켓과 리프레시 토큰이라,
# 잃으면 다시 로그인하고 재연결하면 된다 — 복구 불가능한 쪽은 DB 뿐이다.
elasticache_node_type     = "cache.t4g.micro"
elasticache_replica_count = 0
```

### DB는 영구적이지만, 지금은 잃을 데이터가 없다

DB는 다르다. 잃으면 되돌릴 수 없다. 그런데도 Multi-AZ를 끈 것은 **지금 켜는 것과 나중에 켜는 것의 차이가 없기 때문이다.** 단일 AZ에서 Multi-AZ로 바꾸는 것은 교체도 다운타임도 없는 제자리 변경이다. 실사용자가 들어오기 전에는 잃을 데이터가 없으니, 그 전에 돈을 낼 이유가 없다.

그동안의 방어선은 백업이다.

```hcl
rds_multi_az                     = false
rds_backup_retention_period      = 14
rds_performance_insights_enabled = true
rds_deletion_protection          = true
rds_skip_final_snapshot          = false
```

다만 "백업이 있으니 괜찮다"로 끝내지 않고, **언제 켜야 하는지**를 설정 옆에 적어 두었다.

```hcl
# 켜야 할 시점: 실사용자 가입이 시작될 때.
# 엔드포인트를 가진 인스턴스를 복원해야 하므로, DB_URL 파라미터를 바꾸고 재배포까지
# 해야 한다 — 새벽에 그 일을 하지 않으려고 사는 것이 Multi-AZ 다.
```

Multi-AZ가 사 주는 것은 데이터가 아니다. 데이터는 PITR로도 돌아온다. **복구 절차를 사람이 하지 않아도 되는 것**을 산다. PITR 복원은 새 엔드포인트를 만들기 때문에 접속 정보를 바꾸고 다시 배포해야 한다. 그 비용이 의미를 갖는 시점은 실사용자가 생기는 순간이다.

---

## 5. RDS는 micro로, 올릴 신호를 미리 정한다

RDS 크기를 정할 때 먼저 떠오르는 것은 커넥션 수다. 계산해 보면 여기서는 병목이 아니다.

| 항목 | 값 |
| --- | --- |
| HikariCP 기본 풀 | 태스크당 10개 |
| prod API 최대 태스크 | 4대 |
| 최대 커넥션 | 40개 |
| `db.t4g.micro` 상한 | 약 85개 |

모자라지는 것은 **버퍼 풀**이다. micro의 버퍼 풀은 약 600 MiB이고, small로 올리면 약 1.2 GiB가 된다. 데이터와 인덱스가 메모리에 다 들어가지 않기 시작하면 디스크를 읽고 쿼리가 느려진다. 그래서 올릴 신호도 커넥션이 아니라 메모리와 디스크 읽기다.

```hcl
# 올릴 시점의 신호: aws.rds.freeable_memory 가 계속 줄거나 read_iops·disk_queue_depth 가
# 오르는 것. 둘 다 버퍼 풀이 모자라 디스크를 읽고 있다는 뜻이다.
rds_instance_class = "db.t4g.micro"
```

신호 하나만 보면 오판하기 쉽다. `freeable_memory`가 줄어드는 것은 버퍼 풀이 차는 정상 동작일 수도 있다. **메모리가 줄면서 동시에 디스크 읽기가 오를 때**가 실제로 모자란 상태다. 커밋 시점에 이 조합을 보는 모니터를 걸었다.

### 올리는 것은 재시작이다

Multi-AZ 전환과 인스턴스 클래스 변경은 둘 다 "제자리 변경"이지만 무게가 다르다.

| 변경 | 다운타임 |
| --- | --- |
| Multi-AZ 켜기 | 없음 |
| `micro` → `small` | **재시작, 몇 분 끊긴다** |

그래서 `apply_immediately`는 꺼 둔다. 기본값도 `false`다. 클래스를 바꿔 apply하면 즉시 반영되지 않고 정비 창에 반영된다.

```hcl
backup_window      = "18:00-19:00"
maintenance_window = "sun:19:00-sun:20:00"   # UTC → 월요일 04:00-05:00 KST
```

UTC로는 일요일 저녁이지만 한국 시간으로는 월요일 새벽 4시다. 몇 분 끊겨도 영향이 가장 작을 시간대다. 급하지 않다면 기다리는 편이 안전하고, 급하면 그때 `apply_immediately`를 명시적으로 켠다.

---

## 6. dev Redis를 공유하면 안 되는 이유

prod 전용 Redis를 따로 두면 월 $17이 든다. dev 것을 같이 쓰면 그만큼 아낀다. 작은 돈이지만 "어차피 티켓이랑 토큰뿐인데"라는 생각이 들 만했다. 공유하면 안 되는 이유는 **키 설계**에 있다.

```kotlin
object RealtimeKeys {
    const val TICKET_KEY_PREFIX: String = "realtime:ticket:"
    const val EVENT_CHANNEL_PREFIX: String = "realtime:events:"
    const val CONTROL_CHANNEL_PREFIX: String = "realtime:control:"

    fun ticketKey(ticket: String): String = "$TICKET_KEY_PREFIX$ticket"
    fun eventChannel(userId: Long): String = "$EVENT_CHANNEL_PREFIX$userId"
    fun controlChannel(userId: Long): String = "$CONTROL_CHANNEL_PREFIX$userId"
}
```

키에 **환경 접두사가 없다.** 그리고 티켓 키는 그 자체가 자격 증명이다. 게이트웨이는 접속하는 사람이 누구인지 모르는 상태에서 `realtime:ticket:{티켓}`을 조회하고, 값이 있으면 그 사용자로 연결을 연다. 설계 이유는 [실시간을 별도 배포 단위로 떼고 티켓으로 인증하기](./실시간을_별도_배포_단위로_떼고_티켓으로_인증하기.md)에 적었다.

이 상태에서 Redis를 공유하면 이렇게 된다.

| 공유하면 | 결과 |
| --- | --- |
| dev API가 발급한 티켓 | prod 게이트웨이가 그대로 받아 **prod 스트림을 연다** |
| 이벤트 채널 `realtime:events:{userId}` | dev의 사용자 42와 prod의 사용자 42가 **같은 채널을 듣는다** |
| 제어 채널 | dev에서 탈퇴한 42번 때문에 **prod 42번의 연결이 끊긴다** |
| dev 환경 삭제 | prod 리프레시 토큰이 사라져 **prod 사용자 전원이 로그아웃** |

users.id가 `AUTO_INCREMENT`라서 두 환경에 같은 번호가 반드시 존재한다. 우연히 겹치는 것이 아니라 **확정적으로 겹친다.** 거기에 VPC도 다르고, dev는 버려도 되게 만든 환경이다. 버려도 되는 환경에 운영 사용자의 세션을 걸 수는 없다.

환경 접두사를 키에 넣으면 공유가 가능해진다. 하지만 그 경우에도 dev를 지우는 순간 prod가 함께 영향을 받는 구조는 남는다. $17로 사기에는 위험이 너무 크다.

---

## 7. 그래서 얼마인가

| 상태 | 월 비용 |
| --- | --- |
| 평시 (API 2대 + 게이트웨이 2대) | 약 $284 |
| 오토스케일링 최대 (각 4대) | 약 $354 |
| 목표 예산 | 60만 원 |

어느 쪽이든 Datadog 비용을 넣을 자리가 남는다. 태스크 수가 늘어도 최대 여덟 대라, 공인 IP 비용이 NAT 게이트웨이를 앞지르는 열 대 언저리에는 닿지 않는다. 그 지점을 넘으면 `nat_gateway_enabled`를 다시 켜면 된다.

줄인 것과 남긴 것을 나란히 보면 기준이 드러난다.

| 줄였다 | 이유 | 남겼다 | 이유 |
| --- | --- | --- | --- |
| 태스크 크기 | 측정값이 남았다 | 태스크 2대 | 한 대 장애·AZ 장애 |
| RDS small → micro | 커넥션이 아니라 버퍼 풀이 기준, 아직 여유 | 백업 14일 + PITR | 유일한 영구 손실 대상 |
| Multi-AZ | 나중에 무중단으로 켤 수 있다 | 삭제 보호, 최종 스냅숏 | 되돌릴 수 없는 실수 방지 |
| Redis 복제본 | 잃어도 재로그인으로 복구 | prod 전용 Redis | 티켓 키가 곧 자격 증명 |

---

## 느낀 점

**운영 설정의 "넉넉함"은 근거가 아니다.** 처음 prod 파일에는 dev보다 한 단계 큰 값이 이유 없이 들어 있었다. dev에서 측정하니 API 컨테이너는 메모리 한도의 약 3분의 1, 힙 상한의 약 5분의 1만 쓰고 있었다. 크게 잡은 값은 틀려도 장애로 이어지지 않으므로 운영 중에 검증될 기회가 없다. 그래서 크게 잡은 값일수록 측정값과 비교해 근거를 확인해야 한다.

**같은 "이중화"라도 대상별로 잃었을 때의 결과를 나눠 봐야 한다.** Multi-AZ와 Redis 복제본은 비용표에서 나란히 있었지만, RDS를 잃으면 데이터가 영구 손실되고 Redis를 잃으면 사용자가 다시 로그인하면 된다. "잃으면 되돌릴 수 있는가"를 기준으로 하면 Redis 복제본은 필요하지 않다. RDS의 Multi-AZ도 **나중에 다운타임 없이 켤 수 있으므로** 실사용자가 생기기 전에는 비용을 낼 필요가 없었다. 이번 비용 결정의 기준은 "필요한가"보다 "나중에 추가하는 비용이 얼마인가"였다.

**줄일 때는 다시 올릴 신호를 같이 적어야 한다.** micro로 내리는 것은 설정값 하나를 바꾸는 일이고, 언제 다시 올릴지는 따로 정해야 한다. RDS 크기의 기준이 커넥션 수가 아니라 버퍼 풀이라는 것을 계산해 두지 않았다면, 문제가 생겼을 때 커넥션 수부터 확인했을 것이다. 신호를 주석에 적고 모니터를 걸어 두면, 축소 결정과 함께 다시 올릴 조건이 기록된다.

**절감액이 가장 작은 선택이 위험은 가장 컸다.** dev와 Redis를 공유해서 아끼는 월 $17은 이번 결정에서 가장 작은 금액이었다. 그러나 Redis 키에 환경 접두사가 없고 티켓 키가 자격 증명이므로, 공유하면 dev에서 발급한 티켓으로 prod 스트림이 열린다. 이 위험은 인프라 구성만 봐서는 드러나지 않고 키 설계를 봐야 드러난다. 인프라 비용을 결정할 때도 관련 애플리케이션 코드를 확인해야 한다.

---

## 정리

- prod 크기는 **dev 측정값**으로 정했다. API 메모리 550/1536 MiB, 힙 149/742 MiB, CPU 평균 3.5%
- 같은 비용이면 **큰 태스크 하나보다 작은 태스크 둘**이 낫다. 한 대 장애와 AZ 장애를 견딘다
- 사이드카까지 모든 컨테이너에 하드 한도를 걸고, **한도의 합이 태스크 메모리 안**에 들게 한다
- 이중화는 **"잃으면 영구적인가"**로 나눈다. Redis(티켓·리프레시 토큰)는 재로그인으로 복구되니 복제본을 두지 않는다
- Multi-AZ는 **나중에 무중단으로 켤 수 있어서** 실사용자가 생길 때까지 미룬다. 그동안은 백업 14일 + PITR
- Multi-AZ가 사 주는 것은 데이터가 아니라 **사람이 복구 절차를 밟지 않아도 되는 것**이다
- RDS 크기의 기준은 커넥션(40/85)이 아니라 **버퍼 풀**이다. `freeable_memory` 하락과 `read_iops` 상승이 함께 보일 때 올린다
- 인스턴스 클래스 변경은 **재시작**이라 `apply_immediately`를 끄고 정비 창(월 04:00 KST)에 맡긴다
- Redis 키에 환경 접두사가 없고 **티켓 키가 곧 자격 증명**이라, dev와 prod는 Redis를 공유하지 않는다
- 예산은 평시 약 $284, 최대 약 $354. 목표 안에서 관측 비용을 넣을 자리를 남겼다

## 참고

- [Amazon ECS task definition parameters — Memory](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/task_definition_parameters.html)
- [Amazon RDS Multi-AZ deployments](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Concepts.MultiAZ.html)
- [Modifying an Amazon RDS DB instance — apply immediately](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/Overview.DBInstance.Modifying.html)
- [Restoring a DB instance to a specified time (PITR)](https://docs.aws.amazon.com/AmazonRDS/latest/UserGuide/USER_PIT.html)
- [Amazon ECS service auto scaling — target tracking](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/service-autoscaling-targettracking.html)
- [InnoDB Buffer Pool — MySQL Reference Manual](https://dev.mysql.com/doc/refman/8.4/en/innodb-buffer-pool.html)
