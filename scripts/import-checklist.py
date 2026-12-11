"""Build a traceable 92-item acceptance ledger from the supplied PDF and status map."""
import argparse
import json
import re
from pathlib import Path
from collections import Counter
from pypdf import PdfReader

parser = argparse.ArgumentParser()
parser.add_argument("pdf", type=Path, nargs='?')
args = parser.parse_args()
root = Path(__file__).resolve().parents[1]
text = "\n".join(page.extract_text() for page in PdfReader(args.pdf).pages) if args.pdf and args.pdf.exists() else ''
pattern = r"\b([A-M]\d{2})\s+(.+?)\s*Đạt khi:\s*(.+?)\s*Hiện trạng:\s*(.+?)\s*Bằng chứng:\s*([^\n]+)"
items = []
updates = json.loads((root / 'docs/acceptance/status.json').read_text(encoding='utf-8'))
for match in re.finditer(pattern, text, re.S):
    code, title, criterion, original, proof = match.groups()
    clean = lambda value: re.sub(r"\s+", " ", value).strip()
    update = updates.get(code, {"state": "CHƯA XÁC MINH", "evidence": "Cần thực hiện và lưu bằng chứng trên bản cuối."})
    items.append({"id": code, "priority": "P2" if code[0] == 'M' else "P1" if code[0] in 'GHIJ' else "P0", "title": clean(title), "criterion": clean(criterion), "original_status": clean(original), "required_evidence": clean(proof), **update})
if len(items) != 92 or len({item['id'] for item in items}) != 92:
    if text:
        raise ValueError(f"Expected 92 unique items, got {len(items)}")
    # The PDF was read in the working session. Retain its 92-code title index if
    # the original Downloads file has subsequently moved; do not invent quotes.
    for line in (root / 'docs/acceptance/titles.txt').read_text(encoding='utf-8').splitlines():
        code, title = line.split('|', 1)
        update = updates.get(code, {"state": "CHƯA XÁC MINH", "evidence": "Cần thực hiện và lưu bằng chứng."})
        items.append({"id": code, "priority": "P2" if code[0] == 'M' else "P1" if code[0] in 'GHIJ' else "P0", "title": title, "criterion": "Đối chiếu tiêu chí chi tiết trong PDF đã đọc đầu phiên; đây là chỉ mục diễn giải, không phải trích nguyên văn.", **update})
    if len(items) != 92 or len({item['id'] for item in items}) != 92:
        raise ValueError('Invalid retained title index')
counts = Counter(item['state'] for item in items)
lines = ['# NGHIỆM THU 92 MỤC GLUCOCARE', '', 'Cập nhật: 04/11/2026. Trích tiêu chí từ PDF người dùng; trạng thái theo mã nguồn và bằng chứng thực thi của đợt này.', '', '**ĐÃ XÁC MINH**: có bằng chứng trong phạm vi ghi rõ. **MỘT PHẦN**: còn thiếu bằng chứng/điều kiện. **CÓ MÃ, CHỜ THIẾT BỊ/DỊCH VỤ**: chưa được xem là gửi/chạy thật. **PHỤ THUỘC BÊN NGOÀI** và **CHƯA XÁC MINH** không tính hoàn thành.', '', 'Không quy đổi số mục thành phần trăm sẵn sàng lâm sàng hoặc production. Kết quả phải đối chiếu source manifest và báo cáo kiểm thử cuối.', '', '## Thống kê trạng thái', '', '| Trạng thái | Số mục |', '|---|---:|']
lines.extend(f"| {state} | {count} |" for state, count in sorted(counts.items()))
for group in 'ABCDEFGHIJKLM':
    lines.extend(['', f'## Nhóm {group}', '', '| Mã | Công việc | Trạng thái | Bằng chứng / phần còn lại |', '|---|---|---|---|'])
    for item in items:
        if item['id'][0] == group:
            lines.append(f"| {item['id']} ({item['priority']}) | {item['title']} | {item['state']} | {item['evidence'].replace('|', '/')} |")
lines.extend(['', '## Điều kiện bên ngoài cần cung cấp', '', '- Expo project/FCM/APNs và thiết bị đã cấp quyền để kiểm tra push thật.', '- Điện thoại Android/iOS mục tiêu để nghiệm thu ngoài emulator.', '- Tên miền và staging server để cấp chứng chỉ HTTPS thực tế.', '- Nguồn thực phẩm cụ thể và chuyên gia có trách nhiệm duyệt quy tắc/dataset.', '- Quyền remote repository/CI, thông tin sinh viên/giảng viên và mẫu báo cáo của trường.', '- SDK/API thiết bị được phép sử dụng, dataset hợp pháp và thủ tục nghiên cứu cho P2.', ''])
(root / 'docs/acceptance/checklist.json').write_text(json.dumps({"source_pdf": args.pdf.name if args.pdf else 'GlucoCare_Checklist_Hoan_Thien_He_Thong_04-11-2026.pdf', "full_pdf_available_at_generation": bool(text), "updated": "2026-11-04", "items": items}, ensure_ascii=False, indent=2)+'\n', encoding='utf-8')
(root / 'docs/CHECKLIST_NGHIEM_THU_92_MUC.md').write_text('\n'.join(lines), encoding='utf-8')
print(f"Imported {len(items)} items: {dict(counts)}")
