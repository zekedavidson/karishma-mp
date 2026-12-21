package edu.spp.client;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.spp.service.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.*;
import java.net.http.*;
import java.time.Duration;

@Component
public class MlClient {
    private final HttpClient client=HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(4)).build();
    private final String base,key;private final ObjectMapper json;
    public MlClient(@Value("${app.ml-url}")String base,@Value("${app.ml-key}")String key,ObjectMapper json){URI uri=URI.create(base);if(!"http".equals(uri.getScheme())||!"127.0.0.1".equals(uri.getHost()))throw new IllegalArgumentException("ML_SERVICE_URL must use http://127.0.0.1");if(key.isBlank())throw new IllegalArgumentException("ML_INTERNAL_KEY is required");this.base=base;this.key=key;this.json=json;}
    public Object call(String path,Object body){try{var builder=HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofMinutes(path.equals("/train")?15:1)).header("X-Internal-Key",key).header("Content-Type","application/json");if(body==null)builder.GET();else builder.POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));var response=client.send(builder.build(),HttpResponse.BodyHandlers.ofString());if(response.statusCode()>=400)throw new ApiException(response.statusCode()==409?409:503,"ML_UNAVAILABLE",response.statusCode()==409?"Train models before requesting predictions":"The model service could not complete this request");return json.readValue(response.body(),Object.class);}catch(ApiException e){throw e;}catch(InterruptedException e){Thread.currentThread().interrupt();throw new ApiException(503,"ML_UNAVAILABLE","The model request was interrupted");}catch(Exception e){throw new ApiException(503,"ML_UNAVAILABLE","The model service is unavailable. Check that it is running.");}}
}
