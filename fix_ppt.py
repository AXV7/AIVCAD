"""Fix remaining untranslated text in the modified PPT."""
from pptx import Presentation
from pptx.util import Pt
import glob
import os

# Find the modified PPT
files = glob.glob(r"E:\java\AI-ParamCAD\AI-ParamCAD_*.pptx")
if not files:
    print("No file found!")
    exit(1)

prs = Presentation(files[0])

def all_shapes(slide):
    for shape in slide.shapes:
        yield shape
        if shape.shape_type == 6:
            for child in shape.shapes:
                yield from _recurse(child)

def _recurse(shape):
    yield shape
    if hasattr(shape, 'shapes'):
        for child in shape.shapes:
            yield from _recurse(child)

def replace_in_slide(slide, old, new):
    for shape in all_shapes(slide):
        if shape.has_text_frame:
            tf = shape.text_frame
            for para in tf.paragraphs:
                for run in para.runs:
                    if old in run.text:
                        run.text = run.text.replace(old, new)

# Slide 17 (index 16) - Fix SD-trainer and missed texts
slide = prs.slides[16]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if 'SD-trainer' in text:
            old_text = shape.text_frame.paragraphs[0].runs
            if old_text:
                for run in old_text:
                    run.text = run.text.replace('SD-trainer', '优化策略')
                    run.text = run.text.replace('核心参数设置', '算法参数配置')
        if '技能展示1：以台灯模型训练为例，设计关键参数，快速训练LoRA模型' in text:
            for para in shape.text_frame.paragraphs:
                for run in para.runs:
                    if '技能展示1' in run.text:
                        run.text = run.text.replace('技能展示1：以台灯模型训练为例，设计关键参数，快速训练LoRA模型',
                                                    '优化案例1：梁结构参数自动寻优 — GridSearch vs Nelder-Mead')
                    elif '台灯模型训练' in run.text:
                        run.text = run.text.replace(run.text, '优化案例1：梁结构参数自动寻优 — GridSearch vs Nelder-Mead')

print("Slide 17 fixed.")

# Slide 20 (index 19) - Fix SD-trainer and missed texts
slide = prs.slides[19]
for shape in all_shapes(slide):
    if shape.has_text_frame:
        text = shape.text_frame.text.strip()
        if 'SD-trainer' in text:
            old_text = shape.text_frame.paragraphs[0].runs
            if old_text:
                for run in old_text:
                    run.text = run.text.replace('SD-trainer', '评估系统')
                    run.text = run.text.replace('核心参数设置', '评价维度配置')
        if '技能展示2：模型训练的评估与优化' in text:
            for para in shape.text_frame.paragraphs:
                for run in para.runs:
                    if '技能展示2' in run.text:
                        run.text = run.text.replace('技能展示2：模型训练的评估与优化',
                                                    '优化评估：多求解器综合评分与安全系数校核')
                    elif '模型训练的评估与优化' in run.text:
                        run.text = run.text.replace(run.text, '优化评估：多求解器综合评分与安全系数校核')

print("Slide 20 fixed.")

# Also fix any remaining occurrences across slides
for i, slide in enumerate(prs.slides):
    for shape in all_shapes(slide):
        if shape.has_text_frame:
            text = shape.text_frame.text.strip()
            if '情景剧演绎' in text:
                for para in shape.text_frame.paragraphs:
                    for run in para.runs:
                        run.text = run.text.replace('情景剧演绎', '行业痛点分析')
            if '智绘工品' in text:
                for para in shape.text_frame.paragraphs:
                    for run in para.runs:
                        run.text = run.text.replace('智绘工品', 'AI-ParamCAD')

# Save to a clean filename
dst = r"E:\java\AI-ParamCAD\AI-ParamCAD_项目展示.pptx"
prs.save(dst)
print(f"Saved to: {dst}")
