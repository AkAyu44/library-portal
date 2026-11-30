"""Helpers shared by the report builders of labs 12 and 13 (the same functions as in docs/lab11/build_report.py,
packaged once so that each lab's script contains only its own content).

    kit = Kit(doc, lab_dir)
    kit.h1(...); kit.para(...); kit.code(...); kit.figure(...); kit.table(...)
"""
import re
from pathlib import Path

from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / 'src' / 'main' / 'java' / 'kz' / 'iitu' / 'library'
RES = ROOT / 'src' / 'main' / 'resources'
TEST = ROOT / 'src' / 'test' / 'java' / 'kz' / 'iitu' / 'library'


def shade(cell, hex_fill):
    pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement('w:shd')
    shd.set(qn('w:val'), 'clear')
    shd.set(qn('w:color'), 'auto')
    shd.set(qn('w:fill'), hex_fill)
    pr.append(shd)


class Kit:
    def __init__(self, doc, lab_dir):
        self.doc = doc
        self.img = Path(lab_dir) / 'img'
        self.outdir = Path(lab_dir) / 'out'
        self.FIG, self.TAB, self.LST = {}, {}, {}

    # ---- text
    def h1(self, text):
        self.doc.add_heading(text, 1)

    def h2(self, text):
        self.doc.add_heading(text, 2)

    def para(self, text):
        p = self.doc.add_paragraph(text)
        p.paragraph_format.space_after = Pt(6)
        return p

    def rich(self, *parts):
        """parts: plain str, or ('b' | 'i' | 'c', text) for bold, italic, code."""
        p = self.doc.add_paragraph()
        for part in parts:
            if isinstance(part, str):
                p.add_run(part)
                continue
            kind, text = part
            r = p.add_run(text)
            r.bold = kind == 'b'
            r.italic = kind == 'i'
            if kind == 'c':
                r.font.name = 'Consolas'
                r.font.size = Pt(10.5)
        p.paragraph_format.space_after = Pt(6)
        return p

    def bullets(self, items):
        for item in items:
            p = self.doc.add_paragraph(item, style='List Bullet')
            p.paragraph_format.space_after = Pt(2)

    def page_break(self):
        self.doc.add_paragraph().add_run().add_break(WD_BREAK.PAGE)

    # ---- listings, figures, tables
    def code(self, text, key, caption, size=8.5):
        self.LST[key] = len(self.LST) + 1
        c = self.doc.add_paragraph()
        c.add_run(f'Listing {self.LST[key]}. ').bold = True
        c.add_run(caption).italic = True
        c.paragraph_format.space_after = Pt(2)
        c.paragraph_format.keep_with_next = True
        t = self.doc.add_table(rows=1, cols=1)
        t.alignment = WD_TABLE_ALIGNMENT.CENTER
        cell = t.rows[0].cells[0]
        shade(cell, 'F4F6FA')
        p = cell.paragraphs[0]
        lines = text.rstrip('\n').split('\n')
        for i, line in enumerate(lines):
            r = p.add_run(line)
            r.font.name = 'Consolas'
            r._element.get_or_add_rPr().get_or_add_rFonts().set(qn('w:eastAsia'), 'Consolas')
            r.font.size = Pt(size)
            if i < len(lines) - 1:
                r.add_break()
        p.paragraph_format.space_after = Pt(0)
        self.doc.add_paragraph().paragraph_format.space_after = Pt(2)

    def figure(self, name, caption, max_w=16.5, max_h=21.0):
        with Image.open(self.img / name) as im:
            w, h = im.size
        width = min(max_w, max_h * w / h)
        self.FIG[name] = len(self.FIG) + 1
        self.doc.add_picture(str(self.img / name), width=Cm(width))
        self.doc.paragraphs[-1].alignment = WD_ALIGN_PARAGRAPH.CENTER
        self.doc.paragraphs[-1].paragraph_format.keep_with_next = True
        c = self.doc.add_paragraph()
        c.alignment = WD_ALIGN_PARAGRAPH.CENTER
        c.add_run(f'Figure {self.FIG[name]}. ').bold = True
        c.add_run(caption).italic = True

    def F(self, name):
        return f'figure {self.FIG[name]}'

    def T(self, key):
        return f'table {self.TAB[key]}'

    def L(self, key):
        return f'listing {self.LST[key]}'

    def table(self, header, rows, key=None, caption=None, widths=None, font=10):
        if caption:
            self.TAB[key] = len(self.TAB) + 1
            c = self.doc.add_paragraph()
            c.add_run(f'Table {self.TAB[key]}. ').bold = True
            c.add_run(caption).italic = True
            c.paragraph_format.keep_with_next = True
        t = self.doc.add_table(rows=1, cols=len(header))
        t.style = 'Table Grid'
        t.alignment = WD_TABLE_ALIGNMENT.CENTER
        for i, h in enumerate(header):
            cell = t.rows[0].cells[i]
            r = cell.paragraphs[0].add_run(h)
            r.bold = True
            r.font.size = Pt(font)
            shade(cell, 'DCE3F0')
        for row in rows:
            cells = t.add_row().cells
            for i, val in enumerate(row):
                r = cells[i].paragraphs[0].add_run(str(val))
                r.font.size = Pt(font)
        if widths:
            for row in t.rows:
                for i, w in enumerate(widths):
                    row.cells[i].width = Cm(w)
        self.doc.add_paragraph().paragraph_format.space_after = Pt(2)

    def qa(self, prefix, items):
        for i, (q, a) in enumerate(items, 1):
            p = self.doc.add_paragraph()
            p.add_run(f'{prefix}{i}. {q}').bold = True
            p.paragraph_format.keep_with_next = True
            p.paragraph_format.space_after = Pt(2)
            self.doc.add_paragraph(a).paragraph_format.space_after = Pt(8)

    # ---- sources and run output
    @staticmethod
    def src(rel):
        return (JAVA / rel).read_text(encoding='utf8')

    @staticmethod
    def res(rel):
        return (RES / rel).read_text(encoding='utf8')

    @staticmethod
    def test(rel):
        return (TEST / rel).read_text(encoding='utf8')

    def out(self, name):
        return (self.outdir / name).read_text(encoding='utf8', errors='replace')

    @staticmethod
    def between(text, start, end=None, include_end=True):
        i = text.index(start)
        if end is None:
            return text[i:]
        j = text.index(end, i + len(start))
        return text[i:j + (len(end) if include_end else 0)]

    @staticmethod
    def strip_package(text):
        return re.sub(r'^package .*?;\n\n(import .*?\n)+\n', '', text, flags=re.S)
