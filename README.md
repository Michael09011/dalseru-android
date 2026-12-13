# DALSERU (달세루)

[English](README.en.md)

사용자 이름과 인격을 설정할 수 있는 Android 온디바이스 AI 비서. 모델 다운로드
후 채팅에 서버나 API 키가 필요하지 않습니다. 선택한 기억은 기기 내부에 보관하며,
알림이 필요한지 로컬 모델이 판단합니다.

## v0.1.0-alpha
- ARM64, Android 9 이상(API 28), target 36. 첫 검증 대상은 Galaxy S22+입니다.
- 초기 **Local Agent**와 패키지 ID가 달라 별도로 설치됩니다. 기존 앱과 데이터는
  건드리지 않습니다. 필요하면 Local Agent의 암호화 백업을 앱 안에서 내보낸 뒤
  달세루에서 가져오세요. 양방향·실기기 이전은 미검증입니다.
- **모델 → 가져오기**에서 LiteRT-LM 형식의 모델을 선택합니다. 가벼운 [Gemma 3
  1B INT4](https://huggingface.co/litert-community/Gemma3-1B-IT)부터 권장하며,
  제공처의 별도 약관이 적용됩니다. 모델 가중치는 APK에 포함하지 않습니다.
- **설정 → 오픈소스 라이선스**에서 고지와 의존성을 볼 수 있습니다.
- WorkManager 알림은 정각을 보장하지 않습니다. 앱 실행·실제 추론·온도·권한·
  백그라운드 알림은 기기별로 [체크리스트](docs/S22-PLUS-TEST-KO.md)를 따르세요.

## 빌드
JDK 21, Android SDK Platform 37.0 및 Build Tools 37.0.0:
```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```
패키지: `io.github.michael09011.dalseru`. APK는 테스트 서명용이며 실제 릴리즈
키는 소스·워크플로에 없습니다. [제3자 고지](THIRD_PARTY_NOTICES.md) ·
[의존성](docs/DEPENDENCIES.md) · [CycloneDX SBOM](docs/sbom.cdx.json) ·
[보안 검토](docs/SECURITY.md)
