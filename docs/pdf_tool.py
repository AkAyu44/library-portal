"""Word -> PDF through Word itself (COM), then the PDF metadata is set to the author, as in labs 10 and 11.
    python docs/pdf_tool.py <report.docx> "<title>"
The copy is made in %TEMP%\\lrep (a short path: Word refuses very long ones), the PDF is copied next to the .docx.
"""
import shutil
import sys
import tempfile
from pathlib import Path

import pymupdf
import win32com.client


def to_pdf(docx_path, title):
    docx_path = Path(docx_path).resolve()
    work = Path(tempfile.gettempdir()) / 'lrep'
    work.mkdir(exist_ok=True)
    src = work / docx_path.name
    shutil.copy(docx_path, src)
    pdf = src.with_suffix('.pdf')
    word = win32com.client.Dispatch('Word.Application')
    word.Visible = False
    try:
        document = word.Documents.Open(str(src))
        document.SaveAs(str(pdf), FileFormat=17)       # 17 = wdFormatPDF
        document.Close(False)
    finally:
        word.Quit()
    pdf_doc = pymupdf.open(str(pdf))
    pdf_doc.set_metadata({**pdf_doc.metadata, 'author': 'Kuat Bektursyn', 'title': title})
    pages = pdf_doc.page_count
    pdf_doc.saveIncr()
    pdf_doc.close()
    target = docx_path.with_suffix('.pdf')
    shutil.copy(pdf, target)
    return target, pages


if __name__ == '__main__':
    target, pages = to_pdf(sys.argv[1], sys.argv[2])
    print(target, pages, 'pages')
