package nl.gn0s1s.baggage
package codec

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets.UTF_8
import java.util.Base64
import scala.annotation.tailrec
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
    Try(sj.read[JoseHeader](noTrailingData(decodeUtf8(decodeBase64Url(encodedHeader)))))
  }

  def encodePayload(claims: ClaimsSet): Try[String] = {
    Try(new String(Base64.getUrlEncoder.withoutPadding.encode(sj.render(claimsSetToMap(claims)).getBytes(UTF_8))))
  }

  def decodePayload(encodedPayload: String): Try[ClaimsSet] = {
    Try(claimsMapToSet(sj.read[ClaimsMap](noTrailingData(decodeUtf8(decodeBase64Url(encodedPayload))))))
  }

  // new String(bytes, UTF_8) silently replaces malformed input with U+FFFD, the parts must be valid UTF-8 (RFC 7519
  // section 7.2, steps 4 and 10)
  private def decodeUtf8(bytes: Array[Byte]): String =
    UTF_8.newDecoder
      .onMalformedInput(CodingErrorAction.REPORT)
      .onUnmappableCharacter(CodingErrorAction.REPORT)
      .decode(ByteBuffer.wrap(bytes))
      .toString

  // https://tools.ietf.org/html/rfc7515#section-2: base64url encoding without padding
  private def decodeBase64Url(encoded: String): Array[Byte] = {
    require(!encoded.contains('='), "base64url encoded value should not be padded")
    Base64.getUrlDecoder.decode(encoded)
  }

  // The header and payload must be completely valid JSON objects (RFC 7519 section 7.2, steps 4 and 10), but ScalaJack
  // stops reading after the first object. Without this check a payload like {"iss":"a"}{"iss":"b"} reads as iss=a,
  // while another parser may read iss=b from the very same token.
  private def noTrailingData(json: String): String = {
    val start = json.indexWhere(!isJsonWhitespace(_))

    if (start >= 0 && json(start) == '{')
      endOfObject(json, start).filter(end => json.drop(end + 1).exists(!isJsonWhitespace(_))).foreach { _ =>
        throw new IllegalArgumentException("unexpected data after the JSON object")
      }

    json
  }

  private def isJsonWhitespace(c: Char): Boolean = c == ' ' || c == '\t' || c == '\n' || c == '\r'

  // index of the closing brace of the object that starts at index i, None if it is not closed
  @tailrec
  private def endOfObject(json: String, i: Int, depth: Int = 0, inString: Boolean = false): Option[Int] =
    if (i >= json.length)
      None
    else
      json.charAt(i) match {
        case '\\' if inString => endOfObject(json, i + 2, depth, inString)
        case '"'              => endOfObject(json, i + 1, depth, !inString)
        case '{' if !inString => endOfObject(json, i + 1, depth + 1, inString)
        case '}' if !inString => if (depth == 1) Some(i) else endOfObject(json, i + 1, depth - 1, inString)
        case _                => endOfObject(json, i + 1, depth, inString)
      }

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
