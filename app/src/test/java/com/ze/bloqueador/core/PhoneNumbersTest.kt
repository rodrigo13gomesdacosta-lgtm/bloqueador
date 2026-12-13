package com.ze.bloqueador.core

import org.junit.Assert.*
import org.junit.Test

class PhoneNumbersTest {
    @Test fun digits_tiraFormatacaoECodigoDoPais() {
        assertEquals("11987654321", PhoneNumbers.digits("+55 (11) 98765-4321"))
        assertEquals("11987654321", PhoneNumbers.digits("5511987654321"))
        assertEquals("03031234567", PhoneNumbers.digits("0303 123 4567"))
        assertEquals("", PhoneNumbers.digits("Privado"))
    }

    @Test fun mesmoNumero_emFormatosDiferentes() {
        val formas = listOf("+55 11 98765-4321", "011 98765 4321", "0 15 11 98765-4321", "98765-4321", "(11)987654321")
        for (a in formas) for (b in formas) assertTrue("$a == $b", PhoneNumbers.same(a, b))
    }

    @Test fun numerosDiferentesNaoBatem() {
        assertFalse(PhoneNumbers.same("11 98765-4321", "11 98765-4322"))
        assertFalse("curto demais nunca bate", PhoneNumbers.same("123", "123"))
        assertFalse(PhoneNumbers.same("", ""))
    }

    @Test fun prefixo() {
        assertTrue(PhoneNumbers.startsWithPrefix("0303 123 4567", "0303"))
        assertTrue(PhoneNumbers.startsWithPrefix("+55 0303 123 4567", "0303"))
        assertTrue(PhoneNumbers.startsWithPrefix("4003-1234", "4003"))
        assertFalse(PhoneNumbers.startsWithPrefix("11 98765-4321", "0303"))
        assertFalse("prefixo vazio não bloqueia tudo", PhoneNumbers.startsWithPrefix("11 98765-4321", " "))
    }

    @Test fun formatacaoBonita() {
        assertEquals("(11) 98765-4321", PhoneNumbers.pretty("+5511987654321"))
        assertEquals("(11) 3456-7890", PhoneNumbers.pretty("1134567890"))
        assertEquals("(11) 98765-4321", PhoneNumbers.pretty("011987654321"))
        assertEquals("0303 123 4567", PhoneNumbers.pretty("03031234567"))
        assertEquals("98765-4321", PhoneNumbers.pretty("987654321"))
        assertEquals("Privado", PhoneNumbers.pretty("Privado"))
    }
}
