# Npwymetica

**Mod Fabric cho Minecraft 1.21.11** – cosmetics 3D từ JSON / Blockbench, animation và đồng bộ Cosmetic + Emote qua LAN hoặc server có cài Npwymetica.

**Nhà phát triển / Tác giả:** `npoc_dwy`

| Thuộc tính | Thông tin |
|---|---|
| **Mod ID** | `npwymetica` |
| **Phiên bản Mod** | `1.0.1` (JAR build: `npwymetica-1.0.1.jar`) |
| **Môi trường** | Client + server relay (LAN / dedicated) |
| **Minecraft** | `1.21.11` |
| **Fabric Loader** | `≥ 0.18.0` (Khuyến nghị `0.20.1`) |
| **Fabric API** | `0.141.7+1.21.11` |
| **Mod Menu** | Không tích hợp API cấu hình trong phiên bản source này |
| **Java** | `21+` |
| **Phím mở menu** | **Right Shift** |
| **Phím Emotes** | **G** |
| **License** | MIT |

---

## Mục lục

1. [Tính năng & Giao diện](#1-tính-năng--giao-diện)
2. [Yêu cầu & Phiên bản](#2-yêu-cầu--phiên-bản)
3. [Cài đặt & Build từ source](#3-cài-đặt--build-từ-source)
4. [Đường dẫn file quan trọng](#4-đường-dẫn-file-quan-trọng)
5. [Dùng trong game & Cấu hình (Mod Menu)](#5-dùng-trong-game--cấu-hình-mod-menu)
6. [Làm model – định dạng JSON đơn giản](#6-làm-model--định-dạng-json-đơn-giản)
7. [Làm model – Blockbench (`.bbmodel`) & Plugin](#7-làm-model--blockbench-bbmodel--plugin)
8. [Animation & Molang](#8-animation--molang)
9. [Texture & Emissive Map](#9-texture--emissive-map)
10. [Điểm gắn (attachPoint)](#10-điểm-gắn-attachpoint)
11. [Transform & Preset](#11-transform--preset)
12. [Glow / Cull / LOD](#12-glow--cull--lod)
13. [Profile Packs & Backup](#13-profile-packs--backup)
14. [Ví dụ có sẵn](#14-ví-dụ-có-sẵn)
15. [Cấu trúc source code & GUI Textures](#15-cấu-trúc-source-code--gui-textures)
16. [Xử lý sự cố](#16-xử-lý-sự-cố)

---

## 1. Tính năng & Giao diện

### Cosmetics 3D
- Mở menu cosmetics bằng **Right Shift**.
- **Preview 3D trực tiếp:** Panel phải vẽ **full player skin** (client player) + các cosmetics đang equip.
- Equip / Unequip từng model; chỉnh **Offset / Rotation / Scale** (có sẵn preset: Hat, Wings, Scale…).
- Hỗ trợ **JSON đơn giản** và **Blockbench `.bbmodel`**.
- **Animation Blockbench:** `loop` / `once` / `hold`, hỗ trợ `position`, `rotation`, `scale`, biểu thức **Molang đơn giản** và **Per-bone animation**.
- **Texture từ thư mục config:** Đặt `.png` cạnh model, **không cần rebuild jar**. Hỗ trợ per-face UV và **Emissive map** (phát sáng từng vùng).
- **Glow** (fullbright), **Cull** (culling mặt sau), **LOD** (giảm chi tiết khi xa).
- Tự lưu equipped + transform + animation (sync nhẹ, debounce ~400ms).
- Đồng bộ Cosmetic và Emote giữa người chơi có cài mod qua Open to LAN hoặc dedicated server có Npwymetica.
- Model/texture được gửi theo từng chunk, cache ở client nhận; chỉ model đang equip được chia sẻ.
- Có nút **LAN: ON/OFF** trong menu để bật/tắt chia sẻ Cosmetic.

### Tương thích GUI & Hiệu năng
- Menu cosmetics là một `Screen` riêng, mở bằng phím **Right Shift**.
- Source hiện tại không chứa `BackgroundHook`, hệ thống background tùy chỉnh hoặc trang cấu hình Mod Menu; các mô tả này không áp dụng cho bản source này.

> **LAN Sync:** Tất cả người chơi cần cài Npwymetica client. Người mở thế giới LAN phải chạy mod; server modded cũng hỗ trợ relay. Nếu server không quảng bá kênh Npwymetica, Cosmetic/Emote vẫn chạy local nhưng không đồng bộ. Người nhận cần mod để giải mã và render model.

---

## 2. Yêu cầu & Phiên bản

Các phiên bản được cấu hình trong `gradle.properties`:

| Thành phần | Phiên bản |
|---|---|
| **Minecraft** | `1.21.11` |
| **Fabric Loader** | `0.20.1` (Tối thiểu `≥ 0.18.0`) |
| **Fabric API** | `0.141.7+1.21.11` |
| **Mod Menu** | Không bắt buộc; chưa có tích hợp Configure |
| **Java** | `21+` |
| **Mod** | `1.0.1` |

---

## 3. Cài đặt & Build từ source

### Người chơi (LAN / multiplayer)

1. Cài Fabric Loader, Fabric API và Npwymetica trên **mọi client** tham gia.
2. Người mở thế giới LAN phải bật Npwymetica trước khi chọn **Open to LAN**.
3. Trong menu Cosmetics, giữ **LAN: ON** để chia sẻ model đang equip; chuyển **LAN: OFF** để ngừng chia sẻ và gỡ trạng thái hiển thị từ xa.
4. Dedicated server cần cài Npwymetica phía server để relay payload. Server vanilla không có mod không thể chuyển tiếp payload tùy chỉnh.

### Cài đặt client cơ bản

1. Cài [Fabric Loader](https://fabricmc.net/use/installer/) cho Minecraft **1.21.11**.
2. Đặt **Fabric API** vào thư mục `.minecraft/mods/`.
3. Đặt file JAR của **Npwymetica** (`npwymetica-x.x.x.jar`) vào `.minecraft/mods/`.
4. Chạy game → nhấn **Right Shift**.
5. Thêm model vào thư mục cosmetics (xem [§4](#4-đường-dẫn-file-quan-trọng)).

### Developer (Build từ source)

Project sử dụng **Java 21** và **Fabric Loom**. Gradle Wrapper đã có sẵn – không cần cài Gradle toàn cục.

```bash
# Trong thư mục project
./gradlew genSources
./gradlew runClient
```

Build file JAR:

```bash
./gradlew build
# File JAR mặc định nằm ở: build/libs/npwymetica-1.0.1.jar
```

---

## 4. Đường dẫn file quan trọng

Tất cả path bên dưới tính từ thư mục `.minecraft` (hoặc thư mục instance của launcher).

| Mục đích | Đường dẫn |
|---|---|
| **Thư mục cosmetics (đặt model vào đây)** | `npwymetica/cosmetics/` |
| File model JSON | `npwymetica/cosmetics/<tên>.json` |
| File Blockbench | `npwymetica/cosmetics/<tên>.bbmodel` |
| Texture cạnh model | `npwymetica/cosmetics/<tên>.png` |
| Emissive map (phát sáng vùng) | `npwymetica/cosmetics/<tên>_e.png` |
| Dữ liệu đang equip (tự sinh) | `npwymetica/equipped.json` |
| Profile packs | `npwymetica/packs/<id>.json` |
| Backup tự động (~20 bản) | `npwymetica/backups/equipped_*.json` |
| Ví dụ trong source | `example_cosmetics/` |

### Cây thư mục khuyến nghị

```text
.minecraft/
└── npwymetica/
        ├── equipped.json            ← tự tạo, đừng sửa tay nếu không cần
        ├── packs/                   ← các profile pack đã lưu
        ├── backups/                 ← backup tự động khi reload
        └── cosmetics/               ← BẠN ĐẶT FILE MODEL VÀO ĐÂY
            ├── crown.json
            ├── crown.png
            ├── angel_wings.json
            ├── my_hat.bbmodel
            ├── my_hat.png
            └── my_hat_e.png
```

> Sau khi thêm/sửa file: trong menu cosmetics bấm **Reload Models**.

---

## 5. Dùng trong game

### Phím & Thao tác Menu Cosmetics

| Thao tác | Cách làm |
|---|---|
| Mở menu | **Right Shift** |
| Equip / Unequip | Bấm tên cosmetic |
| Chỉnh vị trí | Nút **Pos** → Offset / Rot / Scale + Preset |
| Đổi animation | Nút **Anim: …** (cycle qua các clip) |
| Xem trước 3D | Panel bên phải (Full player skin + cosmetics) hoặc nút **View** |
| Nạp lại model | **Reload Models** |
| Bật Glow / Cull / LOD | Trong màn **Pos** |
| Quản lý Pack / Backup | Nút **Packs** hoặc **Backup** |

### Mod Menu

Phiên bản source này chưa triển khai `ModMenuApi` hoặc màn hình Configure. Cài Mod Menu không bổ sung trang cấu hình Npwymetica; hãy dùng phím **Right Shift** để mở menu cosmetics.

---

## 6. Làm model – định dạng JSON đơn giản

Phù hợp cho model ít khối, không cần animation phức tạp.

### Mẫu tối thiểu

```json
{
  "id": "crown",
  "name": "Golden Crown",
  "type": "HAT",
  "attachPoint": "HEAD",
  "texture": "minecraft:textures/block/gold_block.png",
  "defaultTransform": {
    "offsetX": 0,
    "offsetY": 8,
    "offsetZ": 0,
    "rotX": 0,
    "rotY": 0,
    "rotZ": 0,
    "scaleX": 1,
    "scaleY": 1,
    "scaleZ": 1
  },
  "cubes": [
    {
      "from": [-5, 0, -5],
      "to": [5, 2, 5],
      "uv": [0, 0],
      "textureSize": [16, 16]
    }
  ]
}
```

### Các trường

| Trường | Bắt buộc | Mô tả |
|---|---|---|
| `id` | Khuyến nghị | ID duy nhất (mặc định = tên file) |
| `name` | Không | Tên hiển thị trong menu |
| `type` | Không | `HAT`, `WINGS`, `OTHER`… (gợi ý phân loại) |
| `attachPoint` | Không | Xem [§10](#10-điểm-gắn-attachpoint) – mặc định `HEAD` |
| `texture` | Không | `namespace:path` hoặc tên file; ưu tiên `.png` cạnh model |
| `defaultTransform` | Không | Offset / xoay / scale mặc định khi equip |
| `cubes` | Có | Danh sách khối |
| `glow` | Không | `true` = fullbright |
| `cull` | Không | `true` = ẩn mặt sau |
| `lodDistance` | Không | Khoảng cách LOD (block), `0` = tắt |
| `lodSimplify` | Không | `true` = thu nhỏ khi xa |

### Mỗi cube

| Trường | Mô tả |
|---|---|
| `from` | `[x, y, z]` góc nhỏ (đơn vị pixel model, 16 = 1 block) |
| `to` | `[x, y, z]` góc lớn |
| `uv` | `[u, v]` gốc UV kiểu box |
| `textureSize` | `[width, height]` kích thước texture |

---

## 7. Làm model – Blockbench (`.bbmodel`) & Plugin

### Quy trình thủ công

1. Mở [Blockbench](https://www.blockbench.net/).
2. Tạo project **Generic Model** (hoặc Free Model) – không bắt buộc Bedrock/Java entity.
3. Đặt **Resolution** texture (ví dụ 32×32, 64×64).
4. Tạo **cubes / groups**, chỉnh UV (Box UV hoặc per-face).
5. *(Tùy chọn)* Thêm **Animation** – xem [§8](#8-animation--molang).
6. **File → Save Project** → lưu `ten_model.bbmodel`.
7. Xuất hoặc lưu texture thành `ten_model.png` (cùng tên).
8. Copy cả hai file vào `.minecraft/npwymetica/cosmetics/`.
9. Trong game → **Reload Models** → Equip.

### Dùng Plugin Blockbench (Khuyến nghị)

Xem thư mục `blockbench_plugin/` trong source:
1. Mở **Blockbench → Plugins → Load from file** → chọn `npwymetica_export.js`.
2. **File → Export → Export for Npwymetica**.
3. Copy `.bbmodel` + `.png` (và `_e.png` nếu có) vào `config/npwymetica/cosmetics/`.

### Metadata `npwymetica`

Mở file `.bbmodel` bằng trình soạn thảo văn bản (định dạng JSON), thêm object:

```json
"npwymetica": {
  "id": "my_hat",
  "name": "My Cool Hat",
  "type": "HAT",
  "attachPoint": "HEAD",
  "defaultAnimation": "idle",
  "defaultTransform": {
    "offsetY": 8
  },
  "glow": false,
  "cull": false,
  "lodDistance": 48,
  "lodSimplify": true
}
```

### Hierarchy / Pivot & Giới hạn tương thích

Mỗi element Blockbench giữ `origin` (pivot), `rotation`, `name`, `uuid`. Mod tạo `ModelPart` con theo pivot/rotation này để cánh và phụ kiện nhiều mảnh căn đúng hơn.

* **Giới hạn hiện tại:** Outliner/group hierarchy lồng nhau từ Blockbench chưa được dựng đầy đủ thành cây bone lồng nhau; các cube vẫn được dựng thành phần tử con trực tiếp của model root. Do đó, animation nhắm trực tiếp UUID hoặc tên của cube sẽ hoạt động tốt nhất.

---

## 8. Animation & Molang

### Cách tạo trong Blockbench

1. Mở panel **Animate** → **Add Animation** → đặt tên (ví dụ `idle`, `flap`).
2. Chọn bone / group / root → thêm keyframe (**Position**, **Rotation**, **Scale**).
3. Chọn **Loop**: `loop` | `once` | `hold`.
4. Lưu project (`.bbmodel`).

### Hỗ trợ của Mod

| Thành phần | Hỗ trợ |
|---|---|
| **Channel** | `position`, `rotation`, `scale` |
| **Loop** | `loop`, `once`, `hold` |
| **Nội suy** | `linear`, `step` (khác → coi như linear) |
| **Per-bone animation** | Khi có nhiều animator, mod apply **từng xương** lên `ModelPart` con (`uuid`/`name`). Nếu chỉ có 1 animator, mod apply lên toàn bộ model (root). |

### Molang đơn giản

Keyframe dạng chuỗi (string) hỗ trợ: số, toán tử `+ - * /`, `math.sin`, `math.cos`, `math.abs`, `query.anim_time`, `pi`. (Các chuỗi Molang quá phức tạp sẽ fallback về `0`).

Ví dụ:
```text
"math.sin(query.anim_time * 90) * 5"
```

### Gợi ý animation

| Hiệu ứng | Gợi ý |
|---|---|
| Mũ nhún nhẹ | Position Y: `0 → 1 → 0`, loop ~2s |
| Cánh vỗ | Rotation Z (hoặc X) ±10–20°, loop |
| Xoay chậm | Rotation Y tăng dần, loop dài |

---

## 9. Texture & Emissive Map

### Thứ tự ưu tiên texture

1. **File `.png` cạnh model** trong `config/npwymetica/cosmetics/` (load động, không rebuild).
2. Trường `"texture": "namespace:path"` trong JSON.
3. Fallback resource mod: `assets/npwymetica/textures/cosmetics/<id>.png`.

> Nếu texture được nhúng base64 trong `.bbmodel`, lần load đầu mod sẽ tự động **xuất ra file `.png`** cạnh model để bạn dễ tùy chỉnh.

### Emissive map (phát sáng từng vùng)

Đặt file ảnh emissive ngay cạnh model:

```text
config/npwymetica/cosmetics/
  my_hat.png
  my_hat_e.png        # hoặc my_hat_emissive.png / my_hat_glow.png
```

Mod sẽ render pass thứ 2 dạng fullbright với map emissive (vùng màu đen = không phát sáng).

---

## 10. Điểm gắn (attachPoint)

| Giá trị | Gắn vào |
|---|---|
| `HEAD` | Đầu (xoay theo góc nhìn) |
| `BODY` | Thân |
| `LEFT_ARM` | Tay trái |
| `RIGHT_ARM` | Tay phải |
| `LEFT_LEG` | Chân trái |
| `RIGHT_LEG` | Chân phải |
| `CAPE` | Vùng cape (theo thân) |

*Mẹo:* Mũ → `HEAD` + `offsetY` khoảng `6`–`10`. Cánh → `BODY` + `offsetZ` dương nhẹ và `cull: false`.

---

## 11. Transform & Preset

| Trường | Đơn vị | Ý nghĩa |
|---|---|---|
| `offsetX/Y/Z` | pixel model (16 = 1 block) | Dịch chuyển |
| `rotX/Y/Z` | độ | Xoay |
| `scaleX/Y/Z` | hệ số | Thu phóng (Scale) |

**Các preset có sẵn trong màn Pos:** `Model Default`, `Hat`, `Hat High`, `Wings Back`, `Wings Wide`, `Shoulder L`, `Shoulder R`, `Cape`, `Scale 0.5`, `Scale 1.5`, `Zero`.

---

## 12. Glow / Cull / LOD

Có thể cấu hình trong JSON / metadata `npwymetica` hoặc bật/tắt trực tiếp trong màn **Pos**:

```json
"glow": true,
"cull": false,
"lodDistance": 48,
"lodSimplify": true
```

| Flag | Ý nghĩa |
|---|---|
| `glow` | Fullbright – không phụ thuộc ánh sáng môi trường |
| `cull` | `true` = ẩn mặt sau; `false` = hiện cả 2 mặt (khuyên dùng cho cánh mỏng) |
| `lodDistance` | Khoảng cách (block) bắt đầu LOD; `0` = tắt |
| `lodSimplify` | `true` = thu nhỏ khi xa; `false` = ẩn hẳn khi quá xa |

---

## 13. Profile Packs & Backup

Mod hỗ trợ lưu cấu hình cosmetics thành từng bộ (pack) và tự động sao lưu:

- **Packs:** `config/npwymetica/packs/<id>.json` (lưu trạng thái equipped + transform + anim + flags).
- **Backup:** `config/npwymetica/backups/equipped_*.json` (tự động giữ ~20 bản gần nhất).

Trong menu: mở **Packs** để *Save current as pack* / *Apply pack* / *Restore backup*. Bấm **Backup** trên menu chính hoặc mod sẽ tự động backup mỗi khi **Reload**.

---

## 14. Ví dụ có sẵn

Trong thư mục `example_cosmetics/` của source:

| File | Mô tả |
|---|---|
| `crown.json` | Mũ vàng đơn giản (JSON cubes) |
| `angel_wings.json` | Cánh gắn `BODY` |
| `blockbench_hat.bbmodel` | Mũ Blockbench + animation loop ~2s |
| `aurora_halo.bbmodel` | Halo phát sáng, xoay và nhún |
| `storm_wings.bbmodel` | Cánh nhiều feather, có clip Flap / Fold |
| `arcane_backpack.bbmodel` | Ba cụm bone, reactor pulse và thruster |
| `phoenix_tail.bbmodel` | Đuôi lửa nhiều bone, animation sway |
| `crystal_crown.bbmodel` | Vương miện tinh thể, glow và pulse |

Copy các file muốn thử vào `.minecraft/npwymetica/cosmetics/` rồi bấm **Reload Models**. Texture PNG được nhúng trong từng file và tự xuất cạnh model khi tải lần đầu.

---

## 15. Cấu trúc source code & GUI Textures

```text
Npwymetica/
├── build.gradle
├── gradle.properties              # Minecraft / Yarn / Fabric versions
├── gradlew                        # Gradle wrapper
├── blockbench_plugin/             # Plugin xuất model (npwymetica_export.js)
├── example_cosmetics/             # Model mẫu
├── src/main/java/cc/npwymetica/
│   ├── Npwymetica.java
│   ├── client/NpwymeticaClient.java
│   ├── sync/                    # LAN payloads, model chunks and remote cosmetics
│   ├── cosmetic/
│   │   ├── animation/             # AnimClip, AnimChannel, Keyframe
│   │   ├── BlockbenchModelLoader.java
│   │   ├── CosmeticModelBuilder.java
│   │   ├── DynamicTextureHelper.java
│   │   ├── CosmeticManager.java
│   │   ├── TransformPresets.java
│   │   └── RenderFlags.java
│   ├── gui/
│   │   ├── CosmeticsScreen.java
│   │   └── TransformEditScreen.java
│   ├── mixin/PlayerRendererMixin.java
│   └── render/
│       ├── CosmeticFeatureRenderer.java
│       └── PerFaceCubeRenderer.java
└── src/main/resources/
    ├── fabric.mod.json
    └── assets/npwymetica/
        ├── icon.png
        ├── lang/
        └── textures/gui/
            ├── panel.png, button.png, button_hover.png
            └── slot_hat.png, slot_wings.png, slot_other.png
```

---

## 16. Xử lý sự cố

| Triệu chứng | Cách xử lý |
|---|---|
| Không thấy model trong menu | Kiểm tra đường dẫn `config/npwymetica/cosmetics/`, đuôi `.json` / `.bbmodel`, bấm **Reload Models** |
| Model trắng / thiếu texture | Đặt `<id>.png` cạnh file model; hoặc ghi đúng `"texture": "minecraft:..."` |
| Model lệch chỗ | Mở **Pos** → chọn preset **Hat** / **Wings Back** hoặc chỉnh offset |
| Animation không chạy | Kiểm tra `.bbmodel` có `animations`; chọn clip bằng nút **Anim** |
| Cánh chỉ thấy 1 mặt | Tắt **Cull** (`cull: false`) |
| Muốn phát sáng | Bật **Glow** hoặc thêm file `<id>_e.png` |
| Sửa model/texture không đổi | Bấm **Reload Models**; nếu đổi texture, có thể nhấn `F3 + T` |
| Lỗi build | Đảm bảo dùng **Java 21**; chạy `./gradlew --stop` rồi build lại |

---

## Liên hệ / Đóng góp

- Mod có thể chạy local độc lập. Khi **LAN: ON**, chỉ model đang equip, transform, animation và trạng thái Emote được gửi đến người chơi khác có cài Npwymetica; không gửi toàn bộ thư mục cosmetics.
- License: **MIT** (xem file `LICENSE`).
- Chia sẻ model cộng đồng: chỉ cần chia sẻ file `.json` / `.bbmodel` + `.png` (và `_e.png` nếu có).

## Custom capes and Elytra

Place model files (`.json` or `.bbmodel`) in `.minecraft/npwymetica/cosmetics`.
Use the `npwymetica` metadata object in a Blockbench model, or the top-level
fields in the simple JSON format:

- Custom cape: `"type": "CAPE"`, `"attachPoint": "CAPE"`
- Animated cape: `"type": "ANIMATED_CAPE"`, `"attachPoint": "CAPE"`
- Custom Elytra: `"type": "ELYTRA"`, `"attachPoint": "ELYTRA"`

Custom capes and Elytra use the same texture, transform, cube and animation
pipeline as other cosmetics. For an animated cape, create one or more looping
Blockbench animation clips and set `defaultAnimation` to the clip name. Animate
the cape panel/group bones (or named cubes in the simple JSON format) using
position and rotation keyframes. The animation is evaluated continuously while
the cosmetic is rendered. Use the in-game animation selector to switch clips.

Example Blockbench metadata:

```json
{
  "npwymetica": {
    "type": "ANIMATED_CAPE",
    "attachPoint": "CAPE",
    "defaultAnimation": "sway"
  }
}
```

The custom Elytra model is a cosmetic overlay attached to the player model.
It does not replace Minecraft's vanilla Elytra flight physics or grant flight.


## Custom Blockbench Emotes

**Test asset:** [`example_emotes/test_wave.bbmodel`](example_emotes/test_wave.bbmodel) is a minimal looping right-arm wave animation for validating custom emote loading and bone mapping.

**Complex test asset:** [`example_emotes/animation_gauntlet.bbmodel`](example_emotes/animation_gauntlet.bbmodel) contains six clips: Wave, Groove, Cheer, Bow, Robot, and Spin. It targets all six supported player bones (head, body, both arms, and both legs), and includes looping and one-shot clips with rotation and position channels.

To test the full set:
1. Copy the five `.bbmodel` files from `example_cosmetics/` into `.minecraft/npwymetica/cosmetics/`.
2. Launch the game, open Cosmetics with **Right Shift**, and press **Reload Models**.
3. Equip one cosmetic at a time first. Then test combinations to check attachment overlap and render cost.
4. Copy `example_emotes/animation_gauntlet.bbmodel` into `.minecraft/npwymetica/emotes/models/`.
5. Open Emotes with **G**, press **Reload custom emotes**, then test all six clips. Each clip appears as a separate custom emote entry.
6. For multiplayer testing, copy the emote file to every client. Custom emote files are still not transferred by LAN sync.

To test it:
1. Launch the game once with Npwymetica installed so the data folders are created.
2. Copy `example_emotes/test_wave.bbmodel` into `.minecraft/npwymetica/emotes/models/`.
3. Open the Emotes menu with **G** and press **Reload custom emotes**.
4. Select **Npwymetica Test Wave / Wave Test**. The right arm should stay raised and swing side to side.
5. For LAN testing, copy the same file to every player's `npwymetica/emotes/models/` folder. Custom emote model files are not transferred by the current sync protocol.



Emote data is stored separately from cosmetics:

```text
.minecraft/npwymetica/
├── cosmetics/                 # Cosmetic models
└── emotes/
    ├── models/                # One .bbmodel per emote rig
    ├── animations/            # Reserved for future standalone animation files
    └── textures/              # Optional textures used by emote projects
```

1. Create a **Generic Model** project in Blockbench.
2. Add groups/bones named `head`, `body`, `left_arm`, `right_arm`, `left_leg`, and/or `right_leg`. Underscores and camelCase are both accepted.
3. Create one or more animation clips and keyframe their **rotation**, **position**, or **scale** channels.
4. Save the project as a `.bbmodel` file in `.minecraft/npwymetica/emotes/models/`.
5. Open the Emotes menu with **G** and press **Reload custom emotes**.

Each animation clip appears as a separate entry. Its network ID is generated from the file name and clip name. The server relays that ID to other Npwymetica clients.

**Important limitations:** this first implementation uses the Blockbench groups as an animation rig for the existing Minecraft player model. It does not render the model's cubes as a separate 3D character or prop. Only groups mapped to the six player body parts above affect the pose. Every player who should see a custom emote must have the same `.bbmodel` installed locally; custom emote files are not transferred over LAN yet. Built-in emotes continue to work without custom files.
