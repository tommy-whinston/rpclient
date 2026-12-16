package ru.rpclient.agent;

/**
 * Патч одного класса клиента: получает исходный байткод и возвращает изменённый.
 * Реализации будут работать через ASM (ClassReader → ClassWriter).
 */
@FunctionalInterface
public interface ClassPatch {

    byte[] apply(byte[] original) throws Exception;
}
