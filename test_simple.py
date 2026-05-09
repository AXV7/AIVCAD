import matplotlib.pyplot as plt
import numpy as np

fig, ax = plt.subplots(1, 1, figsize=(6, 4))
x = np.linspace(0, 10, 100)
ax.plot(x, np.sin(x))
ax.set_title('Test Chart')

plt.tight_layout(pad=1.5)
plt.savefig(r'E:\java\AI-ParamCAD\test_simple.png', dpi=100,
            bbox_inches='tight', facecolor='white', edgecolor='none')
plt.close()
print("Saved test_simple.png")
