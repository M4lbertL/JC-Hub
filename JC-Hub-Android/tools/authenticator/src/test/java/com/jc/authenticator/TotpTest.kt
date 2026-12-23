package com.jc.authenticator
import org.junit.Test
import org.junit.Assert.*
class TotpTest{
 @Test fun rfc6238(){
  val times=listOf(59L,1111111109L,1111111111L,1234567890L,2000000000L,20000000000L)
  val answers=listOf(listOf("94287082","07081804","14050471","89005924","69279037","65353130"),listOf("46119246","68084774","67062674","91819424","90698825","77737706"),listOf("90693936","25091201","99943326","93441116","38618901","47863826"))
  val seed="1234567890123456789012345678901234567890123456789012345678901234"
  listOf("SHA1","SHA256","SHA512").forEachIndexed{i,algo->times.forEachIndexed{j,time->assertEquals(answers[i][j],Totp.code(seed.take(listOf(20,32,64)[i]).toByteArray(),time,30,8,algo))}}
 }
 @Test fun base32(){assertArrayEquals("12345678901234567890".toByteArray(),Totp.decode32("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"));assertThrows(IllegalArgumentException::class.java){Totp.decode32("NOT A VALID SECRET!")} }
}
