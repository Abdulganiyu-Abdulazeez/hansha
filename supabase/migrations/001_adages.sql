-- Hansha: online adages & proverbs table.
-- The app reads it with the public (publishable/anon) key; nobody can write with that key.
-- Add rows from the Supabase dashboard (Table editor) to grow the adage pool without shipping a new APK.

create table if not exists public.adages (
  id         bigint generated always as identity primary key,
  text       text not null unique check (char_length(text) between 3 and 280),
  origin     text not null default 'Proverb',
  created_at timestamptz not null default now()
);

alter table public.adages enable row level security;

drop policy if exists "Anyone can read adages" on public.adages;
create policy "Anyone can read adages"
  on public.adages for select
  to anon, authenticated
  using (true);

insert into public.adages (text, origin) values
  ('However long the night, the dawn will break.', 'African proverb'),
  ('If you want to go fast, go alone. If you want to go far, go together.', 'African proverb'),
  ('Trust in God, but tie your camel.', 'Arabic proverb'),
  ('The best time to plant a tree was twenty years ago. The second best time is now.', 'Chinese proverb'),
  ('Fall seven times, stand up eight.', 'Japanese proverb'),
  ('No matter how long the rain lasts, there will be a rainbow in the sun.', 'Yoruba proverb'),
  ('Little by little, the bird builds its nest.', 'French proverb'),
  ('A smooth sea never made a skilled sailor.', 'English proverb'),
  ('Do not look where you fell, but where you slipped.', 'African proverb'),
  ('The river that forgets its source will dry up.', 'Yoruba proverb'),
  ('Character is like pregnancy; it cannot be hidden.', 'Yoruba proverb'),
  ('Rain does not fall on one roof alone.', 'Cameroonian proverb'),
  ('Silence is also speech.', 'Fulani proverb'),
  ('A kind word is like a spring day.', 'Russian proverb'),
  ('When the roots are deep, there is no reason to fear the wind.', 'African proverb'),
  ('He who learns, teaches.', 'Ethiopian proverb'),
  ('Patience is the key to contentment.', 'Arabic proverb'),
  ('Better to light a candle than to curse the darkness.', 'Proverb'),
  ('What you sow, you reap.', 'Proverb'),
  ('Gratitude turns what we have into enough.', 'Proverb')
on conflict (text) do nothing;
