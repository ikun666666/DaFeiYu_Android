"""Interoperability fixtures for the Java Office reader and writer."""
from pathlib import Path
from docx import Document
from openpyxl import Workbook, load_workbook
from pptx import Presentation
import sys
folder = Path("build/samples19")
folder.mkdir(parents=True, exist_ok=True)
if "--verify" in sys.argv:
    doc = Document(folder/"new.docx")
    assert [p.text for p in doc.paragraphs] == ["鱼食计划", '一碗饭 & 一杯水 <3']
    wb = load_workbook(folder/"new.xlsx")
    assert list(wb.active.values) == [("餐点","份量","批号"),("白米饭",2,"00123"),("茶",1.25,"=3+5")]
    assert wb.active["C3"].data_type == "s"
    print("Word paragraphs, XML escaping, Excel types and formula-like strings verified")
else:
    doc = Document()
    doc.add_heading("喂养记录", level=1)
    doc.add_paragraph("测试中文 & <2026> 🐳")
    t = doc.add_table(1, 2)
    t.cell(0, 0).text, t.cell(0, 1).text = "早餐", "米饭"
    doc.save(folder/"old.docx")
    wb = Workbook()
    wb.active.title = "计划"
    wb.active["B1"] = "金额"
    wb.active["D3"] = 123.50
    wb.create_sheet("备用").append(["样本",True,"00016"])
    wb.save(folder/"old.xlsx")
    slides = Presentation()
    for i in range(12):
        slides.slides.add_slide(slides.slide_layouts[0]).shapes.title.text=f"页码 {i+1}。"
    slides.save(folder/"old.pptx")
