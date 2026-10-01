package com.simibubi.create.serialization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Every string a Create mixin uses to find its target must exist in the 26.1.2 bytecode.
 *
 * <p>compileJava cannot see these: a method selector, an {@code @At} target, or an {@code @Accessor} name that no
 * longer exists compiles fine and fails only when Mixin applies the class at game start (2026-10-01 audit found nine
 * such mixins). This reads the mixin sources and resolves each reference against the class files on the test
 * classpath (the same patched Minecraft jar and dependencies {@code main} compiles against) with ASM, without
 * loading any class. {@code scripts/mixin-audit.py} is the same check as a standalone report.
 *
 * <p>Not covered: injection-point ordinals, local captures and slice bounds - those need a runtime apply
 * ({@code -Dmixin.env.audit=true}).
 */
class MixinTargetLedgerTest {

	private static final Path MIXINS = Path.of("src/main/java/com/simibubi/create/foundation/mixin");

	/**
	 * Known unresolved references, by mixin, each with the reason it is allowed to stay.
	 * Xaero's world map is an optional mod (CreateMixinPlugin skips these mixins when it is absent) whose 26.1
	 * GuiMap changed shape; it is ported together with the rest of the train-map compat.
	 */
	private static final Map<String, Integer> KNOWN_STALE = Map.of("compat/xaeros/XaeroFullscreenMapMixin", 2);

	private static final Pattern MIXIN = Pattern.compile("@Mixin\\s*\\((.*?)\\)\\s*(?:public|abstract|class|interface|@)", Pattern.DOTALL);
	private static final Pattern INJECTOR = Pattern.compile("@(Inject|Redirect|ModifyArg|ModifyArgs|ModifyVariable|ModifyConstant|"
		+ "WrapOperation|WrapWithCondition|ModifyExpressionValue|ModifyReturnValue|ModifyReceiver)\\s*\\(");
	private static final Pattern ACCESSOR = Pattern.compile("@(Accessor|Invoker)\\s*(?:\\(\\s*(?:value\\s*=\\s*)?\"([^\"]+)\"[^)]*\\))?\\s*"
		+ "(?:@\\w+(?:\\([^)]*\\))?\\s*)*(?:public\\s+|static\\s+|abstract\\s+)*[\\w<>?,\\[\\]. $]+\\s+([\\w$]+)\\s*\\(");
	private static final Pattern SHADOW = Pattern.compile("@Shadow(?:\\s*@\\w+(?:\\([^)]*\\))?)*\\s+"
		+ "(?:(?:public|protected|private|static|final|abstract)\\s+)*[\\w<>?,\\[\\]. $]+?\\s+([\\w$]+)\\s*(\\(|;|=)");
	private static final Pattern AT_TARGET = Pattern.compile("^L([\\w/$]+);([\\w$<>]+)(?::(.+)|(\\(.*))$");

	private final Map<String, ClassNode> classes = new HashMap<>();

	@Test
	void everyMixinTargetResolvesAgainstThe261Bytecode() throws IOException {
		Map<String, List<String>> problems = new TreeMap<>();
		int mixins = 0;
		try (Stream<Path> files = Files.walk(MIXINS)) {
			for (Path file : files.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
				String name = MIXINS.relativize(file).toString().replace('\\', '/').replace(".java", "");
				if (name.equals("CreateMixinPlugin"))
					continue;
				mixins++;
				List<String> found = audit(Files.readString(file));
				if (!found.isEmpty())
					problems.put(name, found);
			}
		}
		assertTrue(mixins > 60, "mixin sources should be found, got " + mixins);

		Map<String, Integer> counts = new TreeMap<>();
		problems.forEach((k, v) -> counts.put(k, v.size()));
		assertEquals(new TreeMap<>(KNOWN_STALE), counts, "unresolved mixin references: " + problems);
	}

	private List<String> audit(String src) {
		Map<String, String> imports = new HashMap<>();
		Matcher imp = Pattern.compile("^import\\s+([\\w.]+\\.(\\w+));", Pattern.MULTILINE).matcher(src);
		while (imp.find())
			imports.put(imp.group(2), imp.group(1));

		List<String> problems = new ArrayList<>();
		Matcher mixin = MIXIN.matcher(src);
		if (!mixin.find())
			return List.of("no @Mixin");
		List<String> targets = new ArrayList<>();
		Matcher classLiteral = Pattern.compile("([\\w.]+)\\.class").matcher(mixin.group(1));
		while (classLiteral.find()) {
			String simple = classLiteral.group(1);
			String head = simple.split("\\.")[0];
			String rest = simple.contains(".") ? simple.substring(simple.indexOf('.') + 1).replace('.', '$') : null;
			targets.add((imports.getOrDefault(head, simple) + (rest != null ? "$" + rest : "")).replace('.', '/'));
		}
		Matcher stringTarget = Pattern.compile("targets\\s*=\\s*\\{?\\s*\"([^\"]+)\"").matcher(mixin.group(1));
		while (stringTarget.find())
			targets.add(stringTarget.group(1).replace('.', '/'));
		for (String t : targets)
			if (node(t) == null)
				problems.add("target class missing: " + t);
		if (!problems.isEmpty())
			return problems;

		Matcher injector = INJECTOR.matcher(src);
		while (injector.find()) {
			int depth = 1, i = injector.end();
			while (depth > 0 && i < src.length()) {
				char c = src.charAt(i++);
				depth += c == '(' ? 1 : c == ')' ? -1 : 0;
			}
			String body = src.substring(injector.end(), i - 1);
			Matcher method = Pattern.compile("method\\s*=\\s*(\\{[^}]*\\}|\"[^\"]*\")").matcher(body);
			if (method.find())
				for (String selector : strings(method.group(1)))
					if (targets.stream().noneMatch(t -> declaresMethod(t, selector)))
						problems.add("@" + injector.group(1) + " method not found: " + selector);
			Matcher at = Pattern.compile("target\\s*=\\s*\"([^\"]+)\"").matcher(body);
			while (at.find()) {
				Matcher ref = AT_TARGET.matcher(at.group(1));
				if (!ref.matches())
					continue;
				String desc = ref.group(3) != null ? ref.group(3) : ref.group(4);
				if (!hierarchyHas(ref.group(1), ref.group(2), desc, ref.group(3) == null, new HashSet<>()))
					problems.add("@At target not found: " + at.group(1));
			}
		}

		Matcher accessor = ACCESSOR.matcher(src);
		while (accessor.find()) {
			String name = accessor.group(2);
			if (name == null) {
				name = accessor.group(3).replaceFirst("^(get|set|is|call|invoke)", "");
				if (!name.equals(name.toUpperCase()))
					name = Character.toLowerCase(name.charAt(0)) + name.substring(1);
			}
			boolean method = accessor.group(1).equals("Invoker");
			String member = name;
			if (targets.stream().noneMatch(t -> hierarchyHas(t, member, null, method, new HashSet<>())))
				problems.add("@" + accessor.group(1) + " not found: " + name);
		}

		Matcher shadow = SHADOW.matcher(src);
		while (shadow.find()) {
			String name = shadow.group(1);
			boolean method = shadow.group(2).equals("(");
			if (targets.stream().noneMatch(t -> hierarchyHas(t, name, null, method, new HashSet<>())))
				problems.add("@Shadow not found: " + name);
		}
		return problems;
	}

	private boolean declaresMethod(String owner, String selector) {
		Matcher m = Pattern.compile("^(?:L[\\w/$]+;)?([\\w$<>]+)(\\*)?(\\(.*)?$").matcher(selector);
		if (!m.matches())
			return false;
		ClassNode node = node(owner);
		return node != null && node.methods.stream()
			.anyMatch(mn -> mn.name.equals(m.group(1)) && (m.group(3) == null || mn.desc.equals(m.group(3))));
	}

	private boolean hierarchyHas(String owner, String name, String desc, boolean method, Set<String> seen) {
		if (owner == null || !seen.add(owner))
			return false;
		ClassNode node = node(owner);
		if (node == null)
			return false;
		if (method) {
			for (MethodNode mn : node.methods)
				if (mn.name.equals(name) && (desc == null || mn.desc.equals(desc)))
					return true;
		} else {
			for (FieldNode fn : node.fields)
				if (fn.name.equals(name) && (desc == null || fn.desc.equals(desc)))
					return true;
		}
		if (hierarchyHas(node.superName, name, desc, method, seen))
			return true;
		for (String itf : node.interfaces)
			if (hierarchyHas(itf, name, desc, method, seen))
				return true;
		return false;
	}

	private ClassNode node(String internalName) {
		return classes.computeIfAbsent(internalName, n -> {
			try (InputStream in = MixinTargetLedgerTest.class.getClassLoader().getResourceAsStream(n + ".class")) {
				if (in == null)
					return null;
				ClassNode node = new ClassNode();
				new ClassReader(in).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
				return node;
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		});
	}

	private static List<String> strings(String blob) {
		List<String> out = new ArrayList<>();
		Matcher m = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(blob);
		while (m.find())
			out.add(m.group(1));
		return out;
	}
}
