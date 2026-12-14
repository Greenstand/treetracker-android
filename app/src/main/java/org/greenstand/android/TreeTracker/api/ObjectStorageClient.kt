/*
 * Copyright 2023 Treetracker
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.greenstand.android.TreeTracker.api

// import com.amazonaws.services.s3.AmazonS3ClientBuilder

import android.annotation.SuppressLint
import android.content.Context
import com.amazonaws.AmazonClientException
import com.amazonaws.AmazonServiceException
import com.amazonaws.ClientConfiguration
import com.amazonaws.auth.CognitoCachingCredentialsProvider
import com.amazonaws.regions.Region
import com.amazonaws.regions.Regions
import com.amazonaws.services.s3.AmazonS3
import com.amazonaws.services.s3.AmazonS3Client
import com.amazonaws.services.s3.model.*
import org.greenstand.android.TreeTracker.BuildConfig
import timber.log.Timber
import java.io.ByteArrayInputStream
import java.io.File
import java.util.*
import java.util.Date
import java.util.UUID
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Suppress("ImplicitDefaultLocale")
class ObjectStorageClient private constructor(
    applicationContext: Context,
) {
    // Not private so debug builds can swap in FakeObjectStorage for e2e tests.
    internal var s3Client: AmazonS3? = null

    init {

        val region = Regions.fromName(BuildConfig.OBJECT_STORAGE_IDENTITY_REGION)

        val credentialsProvider =
            CognitoCachingCredentialsProvider(
                applicationContext,
                BuildConfig.OBJECT_STORAGE_IDENTITY_POOL_ID,
                region,
            )

        if (BuildConfig.USE_AWS_S3) {

            // Acceleration IS available in android SDK
            // https://github.com/aws-amplify/aws-sdk-android/blob/master/aws-android-sdk-s3/src/main/java/com/amazonaws/services/s3/S3ClientOptions.java#L114
            // https://github.com/aws-amplify/aws-sdk-android/issues/515

            val clientRegion = BuildConfig.OBJECT_STORAGE_ENDPOINT
            try {

                // Create an Amazon S3 client that is configured to use the accelerate endpoint.
                val region = Region.getRegion(Regions.fromName(clientRegion))
                s3Client = AmazonS3Client(credentialsProvider, region, ClientConfiguration())

                // Enable Transfer Acceleration for the specified bucket.
                // This line is not necessary
                // s3Client?.setS3ClientOptions(S3ClientOptions.builder().setAccelerateModeEnabled(true).build());
                /*
                s3Client?.setBucketAccelerateConfiguration(
                    SetBucketAccelerateConfigurationRequest (bucketName,
                    BucketAccelerateConfiguration (
                            BucketAccelerateStatus.Enabled
                    )
                ));
                 */

                // Verify that transfer acceleration is enabled for the bucket.
                // You need the right permissions to get this
                /*val accelerateStatus = s3Client?.getBucketAccelerateConfiguration (
                         GetBucketAccelerateConfigurationRequest (bucketName))
                    ?.status
                Timber.tag("Acceleration").d("Bucket accelerate status: " + accelerateStatus)
                 */
            } catch (e: AmazonServiceException) {
                Timber.e(e, "S3 service error during client initialization")
                throw(e)
            } catch (e: Exception) {
                Timber.e(e, "Failed to initialize S3 client")
                throw(e)
            }
        } else {

            s3Client = AmazonS3Client(credentialsProvider)
            s3Client?.setEndpoint(String.format("https://%s/", BuildConfig.OBJECT_STORAGE_ENDPOINT))
        }
    }

    @Throws(AmazonClientException::class)
    fun put(
        path: String,
        lat: Double,
        long: Double,
    ): String {
        val acl = AccessControlList()
        acl.grantPermission(GroupGrantee.AllUsers, Permission.Read)

        val image = File(path)
        val now = Clock.System.now()
            .toLocalDateTime(TimeZone.currentSystemDefault())

        val timeStamp = "%04d.%02d.%02d.%02d.%02d.%02d".format(
            now.year, now.monthNumber, now.dayOfMonth,
            now.hour, now.minute, now.second
        )

        val dosKey = timeStamp + '_' + lat + '_' + long + '_' + UUID.randomUUID() + '_' + image.name
        val poRequest = PutObjectRequest(BuildConfig.OBJECT_STORAGE_BUCKET_IMAGES, dosKey, image)
        poRequest.withAccessControlList(acl)
        s3Client?.putObject(poRequest)

        if (BuildConfig.USE_AWS_S3) {
            return String.format(
                "https://%s.s3.%s.amazonaws.com/%s",
                BuildConfig.OBJECT_STORAGE_BUCKET_IMAGES,
                BuildConfig.OBJECT_STORAGE_ENDPOINT,
                dosKey,
            )
        } else {
            return String.format(
                "https://%s.%s/%s",
                BuildConfig.OBJECT_STORAGE_BUCKET_IMAGES,
                BuildConfig.OBJECT_STORAGE_ENDPOINT,
                dosKey,
            )
        }
    }

    fun uploadBundle(
        jsonBundle: String,
        bundleId: String,
    ) {
        val byteArray = jsonBundle.toByteArray(Charsets.UTF_8)
        val inputStream = ByteArrayInputStream(byteArray)

        val acl = AccessControlList()
        acl.grantPermission(GroupGrantee.AllUsers, Permission.Read)

        val now = Clock.System.now()
            .toLocalDateTime(TimeZone.currentSystemDefault())

        val timeStamp = "%04d-%02d-%02d-%02d-%02d-%02d".format(
            now.year, now.monthNumber, now.dayOfMonth,
            now.hour, now.minute, now.second
        )

        val dosKey = timeStamp + '_'.toString() + UUID.randomUUID() + '_'.toString() + bundleId + ".json"

        val objectMetadata =
            ObjectMetadata().apply {
                contentLength = inputStream.available().toLong()
            }

        val putObjectRequest =
            PutObjectRequest(
                BuildConfig.OBJECT_STORAGE_BUCKET_BATCH_UPLOADS,
                dosKey,
                inputStream,
                objectMetadata,
            ).apply {
                withAccessControlList(acl)
            }

        s3Client?.putObject(putObjectRequest)
    }

    companion object {
        private var INSTANCE: ObjectStorageClient? = null

        fun init(context: Context) {
            INSTANCE = ObjectStorageClient(context)
        }

        fun instance(): ObjectStorageClient = INSTANCE!!
    }
}
