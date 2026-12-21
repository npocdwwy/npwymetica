# Plugin Blockbench – Export for Npwymetica

## Cài đặt

1. Mở [Blockbench](https://www.blockbench.net/).
2. Chọn **File → Plugins → Load plugin from file…**.
3. Chọn `npwymetica_export.js`.

## Sử dụng

1. Tạo model, texture và animation trong Blockbench.
2. Chọn **File → Export → Export for Npwymetica**.
3. Nhập Cosmetic ID, tên hiển thị, loại cosmetic, attach point và offset Y.
4. Chọn animation mặc định nếu cần, rồi nhấn xác nhận.
5. Plugin xuất `<id>.bbmodel`, `<id>.png` và tùy chọn `<id>_e.png`.

## Đưa vào game

Sao chép các file được xuất vào:

```
.minecraft/config/npwymetica/cosmetics/
  my_hat.bbmodel
  my_hat.png
  my_hat_e.png       # optional emissive texture
```

Sau đó vào game và dùng **Right Shift → Reload Models → Equip**.

## Giới hạn tương thích hiện tại

- Loader hiện tại chỉ lấy texture đầu tiên trong danh sách Blockbench. Plugin xuất texture đầu tiên làm texture chính; các texture bổ sung không được xuất thành tài nguyên runtime riêng.
- Loader hiện tại flatten group/outliner hierarchy. Bone hierarchy, group pivot và animation theo từng bone chưa được bảo toàn khi render.
- Animation data được giữ nguyên trong file `.bbmodel`, nhưng việc render animation theo bone phụ thuộc vào nâng cấp loader/renderer.
- Emissive texture phụ được nhận diện theo tên có `emissive`, `glow` hoặc hậu tố `_e`.

Plugin kiểm tra texture và cube trước khi xuất, đồng thời cảnh báo về các giới hạn trên để tránh hiểu nhầm rằng mọi tính năng Blockbench đã được hỗ trợ trong game.
