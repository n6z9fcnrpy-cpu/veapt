// VEAPT - thin IL2CPP binding layer. Everything is resolved by NAME at runtime (no offsets, no signatures).
#pragma once
#include <dlfcn.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>
#include <string>
#include <vector>
#include <unordered_map>

void vlog(const char* fmt, ...);

struct V3 { float x, y, z; };
struct Q4 { float x, y, z, w; };
struct C4 { float r, g, b, a; };

namespace il2 {
typedef void* Obj; typedef void* Klass; typedef void* Meth; typedef void* Field; typedef void* Image;

#define F(ret, name, args) static ret (*name) args;
F(void*, domain_get, ())
F(void**, domain_get_assemblies, (void*, size_t*))
F(Image, assembly_get_image, (void*))
F(const char*, image_get_name, (Image))
F(Klass, class_from_name, (Image, const char*, const char*))
F(Meth, class_get_method_from_name, (Klass, const char*, int))
F(Field, class_get_field_from_name, (Klass, const char*))
F(int, field_get_offset, (Field))
F(void, field_static_get_value, (Field, void*))
F(void, field_static_set_value, (Field, void*))
F(Obj, runtime_invoke, (Meth, void*, void**, Obj*))
F(Obj, object_new, (Klass))
F(Obj, string_new, (const char*))
F(void*, object_unbox, (Obj))
F(Klass, object_get_class, (Obj))
F(const char*, class_get_name, (Klass))
F(const void*, class_get_type, (Klass))
F(Obj, type_get_object, (const void*))
F(void*, thread_attach, (void*))
F(Obj, array_new, (Klass, uintptr_t))
F(uint32_t, gchandle_new, (Obj, int))
F(Klass, class_get_parent, (Klass))
F(void, gchandle_free, (uint32_t))
F(Meth, class_get_methods, (Klass, void**))
F(int, method_get_param_count, (Meth))
F(const void*, method_get_param, (Meth, uint32_t))
F(const char*, type_get_name, (const void*))
F(const char*, method_get_name, (Meth))
#undef F

static void* lib = nullptr;
template <class T> static bool bind(T& fn, const char* name) { fn = (T)dlsym(lib, name); if (!fn) vlog("missing il2cpp export %s", name); return fn != nullptr; }

static bool init(void* handle) {
  lib = handle; bool ok = true;
#define B(n) ok &= bind(n, "il2cpp_" #n);
  B(domain_get) B(domain_get_assemblies) B(assembly_get_image) B(image_get_name) B(class_from_name)
  B(class_get_method_from_name) B(class_get_field_from_name) B(field_get_offset) B(field_static_get_value)
  B(field_static_set_value) B(runtime_invoke) B(object_new) B(string_new) B(object_unbox) B(object_get_class)
  B(class_get_name) B(class_get_type) B(type_get_object) B(thread_attach) B(array_new) B(gchandle_new)
  B(class_get_parent) B(gchandle_free) B(class_get_methods) B(method_get_param_count) B(method_get_param) B(type_get_name) B(method_get_name)
#undef B
  return ok;
}

static std::unordered_map<std::string, Klass> kcache;
static Klass klass(const char* ns, const char* name) {
  std::string key = std::string(ns) + "." + name;
  auto it = kcache.find(key); if (it != kcache.end()) return it->second;
  Klass k = nullptr; size_t n = 0; void** as = domain_get_assemblies(domain_get(), &n);
  for (size_t i = 0; i < n && !k; i++) k = class_from_name(assembly_get_image(as[i]), ns, name);
  if (k) kcache[key] = k; else vlog("class not found: %s", key.c_str());
  return k;
}
static Meth method(Klass k, const char* name, int argc) {
  if (!k) return nullptr; Meth m = class_get_method_from_name(k, name, argc);
  if (!m) vlog("method not found: %s.%s/%d", class_get_name(k), name, argc);
  return m;
}
// pick an overload by exact parameter type names, e.g. {"UnityEngine.Shader"}
static Meth methodSig(Klass k, const char* name, std::vector<const char*> ptypes) {
  if (!k) return nullptr; void* it = nullptr; Meth m;
  while ((m = class_get_methods(k, &it))) {
    if (strcmp(method_get_name(m), name) || method_get_param_count(m) != (int)ptypes.size()) continue;
    bool ok = true;
    for (size_t i = 0; i < ptypes.size() && ok; i++) ok = !strcmp(type_get_name(method_get_param(m, (uint32_t)i)), ptypes[i]);
    if (ok) return m;
  }
  vlog("overload not found: %s.%s/%d", class_get_name(k), name, (int)ptypes.size()); return nullptr;
}
static int fieldOff(Klass k, const char* name) {
  if (!k) return -1; Field f = class_get_field_from_name(k, name);
  if (!f) { vlog("field not found: %s.%s", class_get_name(k), name); return -1; }
  return field_get_offset(f);
}
static void* pin(Obj o) { if (o) gchandle_new(o, 1); return o; }
static uint32_t pinH(Obj o) { return o ? gchandle_new(o, 1) : 0; }
static Obj str(const char* s) { return string_new(s); }
static Obj typeObj(Klass k) { return k ? type_get_object(class_get_type(k)) : nullptr; }

// invoke helpers: returns boxed object (or reference result); unbox for value types
static Obj call(Meth m, void* self, void** args) { if (!m) return nullptr; Obj ex = nullptr; Obj r = runtime_invoke(m, self, args, &ex); if (ex) { vlog("managed exception in call"); return nullptr; } return r; }
template <class T> static T unboxed(Obj o, T def = T()) { return o ? *(T*)object_unbox(o) : def; }
template <class T> static T* at(void* obj, int off) { return (T*)((char*)obj + off); }

// array of managed elements: header 0x20 then data
static int alen(Obj arr) { return arr ? (int)*(uintptr_t*)((char*)arr + 0x18) : 0; }
static void* aptr(Obj arr) { return (char*)arr + 0x20; }
}  // namespace il2
