# 모델 호환성 (실기기 성능 미검증)
| 모델 | 포맷·크기 | 획득 | 용도 |
|---|---|---|---|
| Gemma 3 1B INT4 | LiteRT-LM .litertlm, 약 584 MB | [약관 확인 후 다운로드](https://huggingface.co/litert-community/Gemma3-1B-IT/blob/main/gemma3-1b-it-int4.litertlm) → 가져오기 | S22+ 첫 시도, CPU 대화·행동 판단 |
| Gemma 4 E2B Instruct | LiteRT-LM .litertlm, 2,588,147,712 바이트 | 명시적 앱 다운로드 또는 [원본](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm) | CPU 도구 경로의 기본 후보, 8 GB RAM에서도 타 앱 사용량에 따라 로딩 실패 가능 |
| 기타 | 최대 3 GiB의 .litertlm | 사용자가 출처를 확인한 뒤 가져오기 | 호환성 미검증 |

Gemma 4 다운로드 고정 SHA-256: `181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c`.
모델별 실제 RAM 및 응답 속도는 모델 파일 크기와 다릅니다. 앱은 현재 가용 메모리로 큰 모델을 제한하고, 성공 후 전체 프로세스 PSS와 초당 글자 수를 표시합니다(모델 단독 RAM이나 토큰/초 수치가 아님).
모델은 APK나 소스에 배포하지 않습니다. 제조사 전용 NPU용 파일은 대상으로 검증하지 않았습니다.
