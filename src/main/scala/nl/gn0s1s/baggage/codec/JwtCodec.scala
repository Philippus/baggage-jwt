package nl.gn0s1s.baggage
package codec

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets.UTF_8
import java.util.Base64
import scala.util.Try

import co.blocke.scalajack._
import co.blocke.scalajack.model.{Parser, Stringish, TypeAdapter, Writer}

import algorithm.Algorithm
import claim.ClaimsSet._

object JwtCodec {
  private val sj = ScalaJack().withAdapters(AlgorithmAdapter)

  def encodeHeader(header: JoseHeader): Try[String] = {
    Try(new String(Base64.getUrlEncoder.withoutPadding.encode(sj.render(header).getBytes(UTF_8))))
  }

  def decodeHeader(encodedHeader: String): Try[JoseHeader] = {
    Try(sj.read[JoseHeader](decodeUtf8(Base64.getDecoder.decode(encodedHeader))))
  }

  def encodePayload(claims: ClaimsSet): Try[String] = {
    Try(new String(Base64.getUrlEncoder.withoutPadding.encode(sj.render(claimsSetToMap(claims)).getBytes(UTF_8))))
  }

  def decodePayload(encodedPayload: String): Try[ClaimsSet] = {
    Try(claimsMapToSet(sj.read[ClaimsMap](decodeUtf8(Base64.getDecoder.decode(encodedPayload)))))
  }

  // new String(bytes, UTF_8) silently replaces malformed input with U+FFFD, the parts must be valid UTF-8 (RFC 7519
  // section 7.2, steps 4 and 10)
  private def decodeUtf8(bytes: Array[Byte]): String =
    UTF_8.newDecoder
      .onMalformedInput(CodingErrorAction.REPORT)
      .onUnmappableCharacter(CodingErrorAction.REPORT)
      .decode(ByteBuffer.wrap(bytes))
      .toString

  def encodeSignature(signature: Array[Byte]): Try[String] = {
    Try(new String(Base64.getUrlEncoder.withoutPadding.encode(signature)))
  }
}

object AlgorithmAdapter extends TypeAdapter.===[Algorithm] with Stringish {
  def read(parser: Parser): Algorithm =
    parser.expectString() match {
      case s: String =>
        Algorithm(s).getOrElse(throw new Exception("invalid algorithm specified"))
      case _         =>
        throw new Exception("invalid algorithm specified")
    }

  def write[WIRE](alg: Algorithm, writer: Writer[WIRE], out: scala.collection.mutable.Builder[WIRE, WIRE]): Unit =
    writer.writeString(alg.toString, out)
}
