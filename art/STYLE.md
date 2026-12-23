# Illustration style

One style for every picture in Lisio: word pictures, story scenes, avatars and the fox.
Friendly and soft, but made for adults. Pictures are generated locally with `art/gen/` and reviewed one by one.

## Rules

- **Shapes:** rounded and simplified, few details, no outlines.
- **People and animals:** natural adult proportions, small simple eyes, calm face or gentle smile.
  No oversized heads, big shiny eyes or round pink cheek dots.
- **Colour:** true to life, slightly muted. A banana is yellow and a cat is grey. Use the Lisio colours
  (burnt orange, teal, sand, navy) for clothes, props and backgrounds.
- **Shading:** one gentle, low contrast shade on the subject. No heavy shadows.
- **Background:** every word picture has simple matching surroundings that fill the whole square: a few large
  shapes, paler and less contrasting than the subject. The app rounds the corners.
- **Size:** the subject takes up about two thirds of the frame, so it reads at 60 px.
- **Cut-outs** (transparent background) are only for the fox and the logo. Leave out `--bg` and use `finish.py`.
- **No text** in pictures.
- The picture must show the taught meaning, not just something related to it.

## Writing descriptions

The shared style text is in `art/gen/generate.py`; a description only names the subject.

- Model: Z-Image, about 20 s per picture on an RTX 5080. It follows long, exact descriptions well.
- Name everything that matters: age ("adult"), hair, clothes, furniture, the view (side, front, three-quarter).
- Describe clothes in full, otherwise people come out half dressed.
- Use soft colour names ("denim blue", "mustard", "cream"); a plain "blue" turns neon.
- Things that must not appear go to `NEGATIVE` in `generate.py`, not into the description.
- Say how big the subject is ("large and centred"), otherwise the model draws a small framed picture inside the picture.
- Prefer the whole person doing the action over a close-up of hands.
- Give the surroundings with `--bg`, e.g. "a tiled bathroom wall with a round mirror". Pick a place that supports
  the meaning but does not suggest another taught word.

## Quality check

Look at every accepted picture enlarged and at 60 px. Reject it if any answer is no.

1. Hands: one thumb each, five fingers or a simple closed shape, two arms per person?
2. Animals: right number of legs, ears and tails, joined to the body?
3. Face: eyes level, calm expression, nothing childish?
4. Objects: complete, standing or held properly, every needed part present?
5. No text, logo, signature or stray specks?
6. Would a learner name the right word from the picture alone, also at 60 px?
7. Background: pale, uncluttered, and clearly behind the subject? Nothing floating or cut off by accident?
8. Cut-outs only: no white fringe, holes or leftover background?

Generate at least four variants. If none passes, change the description instead of accepting the least bad one.
