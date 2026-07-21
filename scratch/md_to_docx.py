"""
Script chuyển đổi BaoCao_WebDocTruyenChu.md sang BaoCao_WebDocTruyenChu.docx
"""

import re
from docx import Document
from docx.shared import Pt, Cm, RGBColor, Inches
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_ALIGN_VERTICAL
from docx.oxml.ns import qn
from docx.oxml import OxmlElement
import copy

# ─── Đường dẫn ────────────────────────────────────────────────────────────────
MD_PATH  = r"C:\Users\ACER\.gemini\antigravity-ide\brain\f2393d5e-33d0-452d-818a-1fc0c3fd451d\BaoCao_WebDocTruyenChu.md"
OUT_PATH = r"E:\Du_An_Web_doc_truyen_chu\BaoCao_WebDocTruyenChu.docx"

# ─── Màu sắc (dùng tuple hex để tiện xử lý) ──────────────────────────────────
# Mỗi màu là tuple (r, g, b) - dùng make_color() để tạo RGBColor
def make_color(r, g, b):
    return RGBColor(r, g, b)

def color_hex(r, g, b):
    return '{:02X}{:02X}{:02X}'.format(r, g, b)

# Định nghĩa màu dạng tuple
_C_PRIMARY    = (0x1A, 0x56, 0x99)
_C_SECONDARY  = (0x2E, 0x74, 0xB5)
_C_ACCENT     = (0x4A, 0x90, 0xD9)
_C_TABLE_HDR  = (0x1A, 0x56, 0x99)
_C_BLACK      = (0x1A, 0x1A, 0x1A)
_C_WHITE      = (0xFF, 0xFF, 0xFF)
_C_GRAY_LIGHT = (0xF2, 0xF7, 0xFF)

COLOR_PRIMARY    = make_color(*_C_PRIMARY)
COLOR_SECONDARY  = make_color(*_C_SECONDARY)
COLOR_ACCENT     = make_color(*_C_ACCENT)
COLOR_TABLE_HDR  = make_color(*_C_TABLE_HDR)
COLOR_BLACK      = make_color(*_C_BLACK)
COLOR_WHITE      = make_color(*_C_WHITE)
COLOR_GRAY_LIGHT = make_color(*_C_GRAY_LIGHT)

# ─── Helper: set cell background ──────────────────────────────────────────────
def set_cell_bg(cell, color_tuple):
    """color_tuple = (r, g, b) integers"""
    tc   = cell._tc
    tcPr = tc.get_or_add_tcPr()
    shd  = OxmlElement('w:shd')
    hex_color = color_hex(*color_tuple)
    shd.set(qn('w:val'),   'clear')
    shd.set(qn('w:color'), 'auto')
    shd.set(qn('w:fill'),  hex_color)
    tcPr.append(shd)

def set_cell_border(cell, **kwargs):
    """Set borders for a single cell."""
    tc   = cell._tc
    tcPr = tc.get_or_add_tcPr()
    tcBorders = OxmlElement('w:tcBorders')
    for edge in ('top', 'left', 'bottom', 'right', 'insideH', 'insideV'):
        tag  = OxmlElement(f'w:{edge}')
        vals = kwargs.get(edge, {})
        for k, v in vals.items():
            tag.set(qn(f'w:{k}'), v)
        tcBorders.append(tag)
    tcPr.append(tcBorders)

def add_page_number(doc):
    """Thêm số trang vào footer."""
    section = doc.sections[0]
    footer  = section.footer
    para    = footer.paragraphs[0]
    para.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = para.add_run()
    fldChar1 = OxmlElement('w:fldChar')
    fldChar1.set(qn('w:fldCharType'), 'begin')
    instrText = OxmlElement('w:instrText')
    instrText.set(qn('xml:space'), 'preserve')
    instrText.text = 'PAGE'
    fldChar2 = OxmlElement('w:fldChar')
    fldChar2.set(qn('w:fldCharType'), 'separate')
    fldChar3 = OxmlElement('w:fldChar')
    fldChar3.set(qn('w:fldCharType'), 'end')
    run._r.append(fldChar1)
    run._r.append(instrText)
    run._r.append(fldChar2)
    run._r.append(fldChar3)
    run.font.size = Pt(10)
    run.font.color.rgb = RGBColor(0x88, 0x88, 0x88)

# ─── Tạo Document ──────────────────────────────────────────────────────────────
doc = Document()

# ── Margins ──────────────────────────────────────────────────────────────────
for section in doc.sections:
    section.top_margin    = Cm(2.5)
    section.bottom_margin = Cm(2.5)
    section.left_margin   = Cm(3.0)
    section.right_margin  = Cm(2.0)

# ── Font mặc định ─────────────────────────────────────────────────────────────
style = doc.styles['Normal']
font  = style.font
font.name = 'Times New Roman'
font.size = Pt(13)
font.color.rgb = COLOR_BLACK

# ── Thêm số trang ─────────────────────────────────────────────────────────────
add_page_number(doc)

# ─── Đọc markdown ─────────────────────────────────────────────────────────────
with open(MD_PATH, encoding='utf-8') as f:
    lines = f.readlines()

# ─── Helpers render inline (bold, italic, code) ───────────────────────────────
def render_inline(para, text, base_size=13, base_bold=False, base_color=COLOR_BLACK):
    """Parse **bold**, *italic*, `code` in text and add runs."""
    # Tách tokens bằng regex
    pattern = r'(\*\*[^*]+\*\*|\*[^*]+\*|`[^`]+`)'
    parts   = re.split(pattern, text)
    for part in parts:
        if part.startswith('**') and part.endswith('**'):
            run = para.add_run(part[2:-2])
            run.bold = True
            run.font.size  = Pt(base_size)
            run.font.color.rgb = base_color
        elif part.startswith('*') and part.endswith('*'):
            run = para.add_run(part[1:-1])
            run.italic = True
            run.font.size  = Pt(base_size)
            run.font.color.rgb = base_color
        elif part.startswith('`') and part.endswith('`'):
            run = para.add_run(part[1:-1])
            run.font.name  = 'Courier New'
            run.font.size  = Pt(base_size - 1)
            run.font.color.rgb = RGBColor(0xC7, 0x25, 0x4E)
        else:
            if part:
                run = para.add_run(part)
                run.bold       = base_bold
                run.font.size  = Pt(base_size)
                run.font.color.rgb = base_color

# ─── Xử lý từng dòng ──────────────────────────────────────────────────────────
i = 0
total = len(lines)
in_code_block   = False
code_lines      = []
in_table        = False
table_rows      = []
after_separator = False   # sau dòng ---

def flush_table():
    global table_rows, in_table, doc
    if not table_rows:
        in_table  = False
        table_rows = []
        return

    # Lọc bỏ dòng separator |---|---|...
    data_rows = [r for r in table_rows
                 if not re.match(r'^\|[-| :]+\|$', r.strip())]
    if not data_rows:
        in_table   = False
        table_rows = []
        return

    cols = len(data_rows[0].split('|')) - 2
    if cols <= 0:
        in_table   = False
        table_rows = []
        return

    tbl = doc.add_table(rows=len(data_rows), cols=cols)
    tbl.style = 'Table Grid'
    tbl.alignment = WD_TABLE_ALIGNMENT.CENTER

    for ri, row_str in enumerate(data_rows):
        cells = [c.strip() for c in row_str.strip().strip('|').split('|')]
        for ci, cell_text in enumerate(cells[:cols]):
            cell = tbl.rows[ri].cells[ci]
            cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
            para = cell.paragraphs[0]
            para.paragraph_format.space_before = Pt(3)
            para.paragraph_format.space_after  = Pt(3)
            is_header = ri == 0
            if is_header:
                set_cell_bg(cell, _C_TABLE_HDR)
                para.alignment = WD_ALIGN_PARAGRAPH.CENTER
                render_inline(para, cell_text, base_size=12,
                              base_bold=True, base_color=COLOR_WHITE)
            else:
                bg = _C_GRAY_LIGHT if ri % 2 == 0 else (0xFF, 0xFF, 0xFF)
                set_cell_bg(cell, bg)
                para.alignment = WD_ALIGN_PARAGRAPH.LEFT
                render_inline(para, cell_text, base_size=12,
                              base_bold=False, base_color=COLOR_BLACK)
    doc.add_paragraph()   # khoảng cách sau bảng
    in_table   = False
    table_rows = []

def add_heading(text, level):
    """Thêm heading tuỳ chỉnh theo cấp."""
    para = doc.add_paragraph()
    para.paragraph_format.space_before = Pt(14 if level == 1 else (10 if level == 2 else 8))
    para.paragraph_format.space_after  = Pt(6)
    para.paragraph_format.keep_with_next = True

    if level == 1:
        run = para.add_run(text.upper())
        run.bold       = True
        run.font.size  = Pt(16)
        run.font.color.rgb = COLOR_PRIMARY
        para.alignment = WD_ALIGN_PARAGRAPH.CENTER
        # Gạch chân đoạn
        pPr = para._p.get_or_add_pPr()
        pBdr = OxmlElement('w:pBdr')
        bottom = OxmlElement('w:bottom')
        bottom.set(qn('w:val'), 'single')
        bottom.set(qn('w:sz'), '6')
        bottom.set(qn('w:space'), '4')
        bottom.set(qn('w:color'), '1A5699')
        pBdr.append(bottom)
        pPr.append(pBdr)

    elif level == 2:
        run = para.add_run(text)
        run.bold       = True
        run.font.size  = Pt(14)
        run.font.color.rgb = COLOR_SECONDARY
        para.alignment = WD_ALIGN_PARAGRAPH.LEFT

    elif level == 3:
        run = para.add_run(text)
        run.bold       = True
        run.font.size  = Pt(13)
        run.font.color.rgb = COLOR_ACCENT
        para.alignment = WD_ALIGN_PARAGRAPH.LEFT

    elif level == 4:
        run = para.add_run(text)
        run.bold       = True
        run.font.size  = Pt(13)
        run.font.color.rgb = COLOR_BLACK
        para.alignment = WD_ALIGN_PARAGRAPH.LEFT

    else:
        run = para.add_run(text)
        run.bold       = True
        run.font.size  = Pt(12)
        run.font.color.rgb = COLOR_BLACK

while i < total:
    raw  = lines[i]
    line = raw.rstrip('\n')

    # ── Code block ────────────────────────────────────────────────────────────
    if line.startswith('```'):
        if not in_code_block:
            in_code_block = True
            code_lines    = []
        else:
            # Flush code block
            if code_lines:
                para = doc.add_paragraph()
                para.paragraph_format.space_before = Pt(4)
                para.paragraph_format.space_after  = Pt(4)
                para.paragraph_format.left_indent  = Cm(0.5)
                # Set background-ish via shading on paragraph border
                run = para.add_run('\n'.join(code_lines))
                run.font.name  = 'Courier New'
                run.font.size  = Pt(9)
                run.font.color.rgb = RGBColor(0x2D, 0x2D, 0x2D)
            in_code_block = False
            code_lines    = []
        i += 1
        continue

    if in_code_block:
        code_lines.append(line)
        i += 1
        continue

    # ── Table ─────────────────────────────────────────────────────────────────
    if line.startswith('|'):
        in_table = True
        table_rows.append(line)
        i += 1
        continue
    else:
        if in_table:
            flush_table()

    # ── Separator ─────────────────────────────────────────────────────────────
    if re.match(r'^---+$', line.strip()):
        # Thêm line ngang
        para = doc.add_paragraph()
        para.paragraph_format.space_before = Pt(4)
        para.paragraph_format.space_after  = Pt(4)
        pPr  = para._p.get_or_add_pPr()
        pBdr = OxmlElement('w:pBdr')
        bottom = OxmlElement('w:bottom')
        bottom.set(qn('w:val'), 'single')
        bottom.set(qn('w:sz'), '4')
        bottom.set(qn('w:space'), '1')
        bottom.set(qn('w:color'), 'AAAAAA')
        pBdr.append(bottom)
        pPr.append(pBdr)
        i += 1
        continue

    # ── Headings ──────────────────────────────────────────────────────────────
    m = re.match(r'^(#{1,6})\s+(.*)', line)
    if m:
        level = len(m.group(1))
        text  = m.group(2).strip()
        # Loại bỏ ** bao quanh nếu có
        text  = re.sub(r'^\*\*(.+)\*\*$', r'\1', text)
        add_heading(text, level)
        i += 1
        continue

    # ── Bullet list ───────────────────────────────────────────────────────────
    m = re.match(r'^(\s*)[-*]\s+(.*)', line)
    if m:
        indent_level = len(m.group(1)) // 2
        content      = m.group(2)
        para = doc.add_paragraph()
        para.paragraph_format.space_before = Pt(2)
        para.paragraph_format.space_after  = Pt(2)
        left = Cm(1.0 + indent_level * 0.5)
        para.paragraph_format.left_indent  = left
        # Bullet ký tự
        bullet_run = para.add_run('• ')
        bullet_run.bold       = True
        bullet_run.font.color.rgb = COLOR_SECONDARY
        bullet_run.font.size  = Pt(13)
        render_inline(para, content, base_size=13)
        i += 1
        continue

    # ── Ordered list ──────────────────────────────────────────────────────────
    m = re.match(r'^(\s*)\d+\.\s+(.*)', line)
    if m:
        content = m.group(2)
        num     = re.match(r'^(\d+)\.', line.lstrip()).group(1)
        para    = doc.add_paragraph()
        para.paragraph_format.space_before = Pt(2)
        para.paragraph_format.space_after  = Pt(2)
        para.paragraph_format.left_indent  = Cm(1.0)
        num_run = para.add_run(f'{num}. ')
        num_run.bold       = True
        num_run.font.color.rgb = COLOR_SECONDARY
        num_run.font.size  = Pt(13)
        render_inline(para, content, base_size=13)
        i += 1
        continue

    # ── Blank line ────────────────────────────────────────────────────────────
    if line.strip() == '':
        # Không thêm đoạn trắng thừa nếu vừa xong heading
        doc.add_paragraph().paragraph_format.space_after = Pt(2)
        i += 1
        continue

    # ── Normal paragraph ──────────────────────────────────────────────────────
    para = doc.add_paragraph()
    para.paragraph_format.space_before = Pt(3)
    para.paragraph_format.space_after  = Pt(3)
    para.paragraph_format.first_line_indent = Cm(0.75)
    para.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    render_inline(para, line.strip(), base_size=13)

    i += 1

# Flush table nếu còn
if in_table:
    flush_table()

# ─── Lưu file ─────────────────────────────────────────────────────────────────
doc.save(OUT_PATH)
print("Da tao file: " + OUT_PATH)
