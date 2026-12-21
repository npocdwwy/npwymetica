# Plugin Blockbench – Export for Npwymetica

## Cài đặt

1. Mở [Blockbench](https://www.blockbench.net/)
2. **File → Plugins → Load plugin from file…**
3. Chọn `npwymetica_export.js` (file trong thư mục này)

## Dùng

1. Làm model + (tuỳ chọn) animation + texture
2. **File → Export → Export for Npwymetica**
3. Điền ID, tên, type, attach point, offset Y, animation mặc định, glow/cull
4. Lưu `.bbmodel` và `.png` (và `_e.png` nếu có texture emissive)

## Copy vào game

```
.minecraft/config/npwymetica/cosmetics/
  my_hat.bbmodel
  my_hat.png
  my_hat_e.png          ← optional emissive map
```

Trong game: **Right Shift → Reload Models → Equip**.

## Emissive map

- Đặt texture phụ tên chứa `emissive`, `_e`, hoặc `glow`
- Plugin sẽ export thêm `id_e.png`
- Mod vẽ pass thứ hai fullbright với texture đó
