SELECT t, (SELECT string_agg(word, ' | ') FROM (SELECT word FROM search_bench.word WHERE word % t ORDER BY similarity(t, word) DESC LIMIT 3) w)
FROM unnest(string_to_array('aero runer', ' ')) t;
