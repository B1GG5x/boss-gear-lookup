package com.b1gg5x.bossgear;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import lombok.Value;

/**
 * Boss setups and requirements taken from the Old School RuneScape Wiki
 * (https://oldschool.runescape.wiki), licensed CC BY-NC-SA 3.0.
 */
final class BossData
{
	private BossData()
	{
	}

	@Value
	static class Boss
	{
		String name;
		List<String> requirements;
		List<SkillLevel> skills;
		List<Setup> setups;

		String wikiUrl()
		{
			return "https://oldschool.runescape.wiki/w/" + (name + "/Strategies").replace(' ', '_');
		}
	}

	@Value
	static class SkillLevel
	{
		String skill;
		int level;
		boolean required;
		String note;
	}

	@Value
	static class Slot
	{
		String slot;
		List<String> options;
	}

	@Value
	static class Setup
	{
		boolean equipment;
		String label;
		List<Slot> slots;
		List<String> inventory;
		List<String> notes;
		List<String> runes;
	}

	static List<Boss> load(Gson gson) throws IOException
	{
		try (InputStream in = BossData.class.getResourceAsStream("boss_data.json"))
		{
			if (in == null)
			{
				throw new IOException("boss_data.json missing");
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
			{
				JsonArray arr = gson.fromJson(reader, JsonArray.class);
				List<Boss> out = new ArrayList<>();
				for (JsonElement e : arr)
				{
					out.add(parseBoss(e.getAsJsonObject()));
				}
				out.sort(Comparator.comparing(b -> b.getName().toLowerCase()));
				return Collections.unmodifiableList(out);
			}
		}
	}

	private static Boss parseBoss(JsonObject o)
	{
		List<SkillLevel> skills = new ArrayList<>();
		for (JsonElement e : arr(o.get("sk")))
		{
			JsonArray a = e.getAsJsonArray();
			skills.add(new SkillLevel(a.get(0).getAsString(), a.get(1).getAsInt(),
				"r".equals(a.get(2).getAsString()), a.size() > 3 ? a.get(3).getAsString() : ""));
		}

		List<Setup> setups = new ArrayList<>();
		for (JsonElement e : arr(o.get("x")))
		{
			JsonObject x = e.getAsJsonObject();
			String kind = str(x.get("k"));
			String label = label(x);
			if ("eq".equals(kind))
			{
				List<Slot> slots = new ArrayList<>();
				for (JsonElement s : arr(x.get("sl")))
				{
					JsonArray sa = s.getAsJsonArray();
					slots.add(new Slot(sa.get(0).getAsString(), strings(sa.get(1))));
				}
				setups.add(new Setup(true, label, slots, Collections.emptyList(), Collections.emptyList(), Collections.emptyList()));
			}
			else
			{
				List<Slot> gear = new ArrayList<>();
				for (JsonElement g : arr(x.get("g")))
				{
					JsonArray ga = g.getAsJsonArray();
					gear.add(new Slot(ga.get(0).getAsString(), Collections.singletonList(ga.get(1).getAsString())));
				}
				List<String> inv = new ArrayList<>();
				for (JsonElement it : arr(x.get("it")))
				{
					JsonArray ia = it.getAsJsonArray();
					int n = ia.get(1).getAsInt();
					inv.add(n > 1 ? ia.get(0).getAsString() + " x" + n : ia.get(0).getAsString());
				}
				String name = str(x.get("nm"));
				setups.add(new Setup(false, name.isEmpty() ? label : name, gear, inv, strings(x.get("nt")), strings(x.get("r"))));
			}
		}
		return new Boss(str(o.get("n")), strings(o.get("req")), skills, setups);
	}

	private static String label(JsonObject x)
	{
		String h = str(x.get("h"));
		String t = str(x.get("t"));
		String s = str(x.get("s"));
		String tab = !s.isEmpty() && (t.isEmpty() || s.startsWith(t)) ? s : t;
		String out = h;
		if (!tab.isEmpty() && !tab.equals(h))
		{
			out = out.isEmpty() ? tab : out + ": " + tab;
		}
		if (!s.isEmpty() && !s.equals(tab))
		{
			out += " (" + s + ")";
		}
		return out.isEmpty() ? (x.has("sl") ? "Equipment" : "Inventory") : out;
	}

	private static JsonArray arr(JsonElement e)
	{
		if (e == null || e.isJsonNull())
		{
			return new JsonArray();
		}
		if (e.isJsonArray())
		{
			return e.getAsJsonArray();
		}
		JsonArray a = new JsonArray();
		a.add(e);
		return a;
	}

	private static List<String> strings(JsonElement e)
	{
		List<String> out = new ArrayList<>();
		for (JsonElement s : arr(e))
		{
			if (s.isJsonPrimitive() && !s.getAsString().isEmpty())
			{
				out.add(s.getAsString());
			}
		}
		return out;
	}

	private static String str(JsonElement e)
	{
		return e == null || e.isJsonNull() ? "" : e.getAsString();
	}
}
